package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javafx.scene.paint.Color;

public class GameModel {
    private final int width;
    private final int height;
    
    private final boolean[] obstacles;
    
    // NOUVEAU : Tableau 2D pour les gradients [playerId][mapIndex]
    // Index 0 = Gradient du Joueur 1 (Rouge)
    // Index 1 = Gradient du Joueur 2 (Vert)
    private final int[][] distances; 
    
    private final int[] densityMap;
    
    // NOUVEAU : Carte pour détecter qui occupe quelle case (pour la bagarre)
    private final int[] ownerMap; 

    private final int seed;
    
    // NOUVEAU : Tableau de joueurs
    private final Player[] players;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.densityMap = new int[width * height];
        this.ownerMap = new int[width * height];
        
        // On initialise 2 joueurs
        this.players = new Player[2];
        // Joueur 1 (Rouge) à gauche
        this.players[0] = new Player(0, Color.RED, width/4, height/2);
        // Joueur 2 (Vert) à droite
        this.players[1] = new Player(1, Color.LIME, (width/4)*3, height/2);
        
        // On prépare les tableaux de distances pour chaque joueur
        this.distances = new int[players.length][width * height];
        
        this.seed = new Random().nextInt();
        
        generateMap();
        
        // Spawn des armées (2000 chacun)
        for (Player p : players) {
            p.spawnSafeParticles(2000, width, height, obstacles);
        }
    }

    private void generateMap() {
        Arrays.fill(obstacles, false);
        double scale = 0.02; 
        double threshold = 0.1; 

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double noiseValue = PerlinNoise.noise(x * scale, y * scale, seed);
                if (noiseValue > threshold) {
                    setObstacle(x, y, true);
                }
            }
        }
        addBorders();
        // On nettoie autour des deux curseurs
        for (Player p : players) clearAreaAroundCursor(p);
    }
    
    // --- 1. CALCUL DES GRADIENTS (Pour chaque joueur) ---
    private void gradientCalcul() {
        // Pour chaque joueur, on calcule son propre gradient
        for (int i = 0; i < players.length; i++) {
            computeGradientForPlayer(i);
        }
    }
    
    private void computeGradientForPlayer(int playerIndex) {
        int[] playerDistances = distances[playerIndex];
        Arrays.fill(playerDistances, Integer.MAX_VALUE);
        
        Player p = players[playerIndex];
        int cursorIdx = p.getCursorY() * width + p.getCursorX();
        
        if (obstacles[cursorIdx]) return;

        playerDistances[cursorIdx] = 0;
        
        int[] queue = new int[width * height];
        int tail = 0;
        int tete = 0;
        
        queue[tail++] = cursorIdx;
        
        int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        int[] cost = {10, 10, 10, 10, 14, 14, 14, 14};

        while(tete != tail){
            int current = queue[tete++];
            int cDistances = playerDistances[current];
            int cx = current % width;
            int cy = current / width;

            for (int k = 0; k < 8; k++) { 
                int nx = cx + dx[k];
                int ny = cy + dy[k];

                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    int neighborIdx = ny * width + nx;
                    int newDist = cDistances + cost[k];

                    if (!obstacles[neighborIdx] && playerDistances[neighborIdx] > newDist) {
                        playerDistances[neighborIdx] = newDist;
                        queue[tail++] = neighborIdx;
                    }
                }
            }
        }
    }
    
    // --- 2. DÉPLACEMENT (Tout le monde bouge) ---
    private void moveParticles() {
        Arrays.fill(densityMap, 0);
        
        // On remplit la carte de densité avec TOUTES les particules
        for (Player p : players) {
            for (Particle part : p.getParticles()) {
                 int idx = part.getY() * width + part.getX();
                 if (idx >= 0 && idx < densityMap.length) densityMap[idx]++;
            }
        }

        int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        int MAX_DENSITY = 5; 

        // Chaque joueur bouge ses troupes selon SON gradient
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            int[] myGradient = distances[i]; // Le gradient de ce joueur
            
            for (Particle part : p.getParticles()) {
                int x = part.getX();
                int y = part.getY();
                int idx = y * width + x;
                
                int currentDist = (idx >= 0 && idx < myGradient.length) ? myGradient[idx] : Integer.MAX_VALUE;
                
                if (currentDist == 0 || currentDist == Integer.MAX_VALUE) continue;

                int bestX = x;
                int bestY = y;
                int bestDist = currentDist;

                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    int nIdx = ny * width + nx;
                    
                    if (nIdx < 0 || nIdx >= myGradient.length) continue;
                    
                    int dist = myGradient[nIdx];
                    
                    if (dist < bestDist) {
                        if (densityMap[nIdx] < MAX_DENSITY) {
                            bestDist = dist;
                            bestX = nx;
                            bestY = ny;
                        }
                    }
                }

                if (bestDist < currentDist) {
                    int oldIdx = y * width + x;
                    int newIdx = bestY * width + bestX;
                    densityMap[oldIdx]--;
                    densityMap[newIdx]++;
                    part.setX(bestX);
                    part.setY(bestY);
                }
            }
        }
    }
    
    // --- 3. TICKET 4 : LA BAGARRE (COMBAT) ---
    private void resolveCombat() {
        // Initialisation de la carte des propriétaires (-1 = personne)
        Arrays.fill(ownerMap, -1);
        
        // ÉTAPE A : On place les particules sur la carte pour détecter les collisions
        for (int i = 0; i < players.length; i++) {
            for (Particle p : players[i].getParticles()) {
                int idx = p.getY() * width + p.getX();
                // Si la case est libre, on met l'ID du joueur
                if (idx >= 0 && idx < ownerMap.length) {
                    // Si la case est vide, je la prends
                    if (ownerMap[idx] == -1) {
                        ownerMap[idx] = i;
                    } 
                    // Si elle est déjà occupée par un ENNEMI -> CONFLIT DIRECT !
                    else if (ownerMap[idx] != i) {
                        // Combat immédiat (simplifié : dommage mutuel)
                        p.takeDamage(10);
                    }
                }
            }
        }
        
        // ÉTAPE B : Gestion des conversions
        // On doit gérer les listes avec précaution pour ne pas planter la boucle
        List<Particle> convertedParticles = new ArrayList<>();
        
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            // On utilise un itérateur pour pouvoir supprimer proprement
            var it = p.getParticles().iterator();
            while (it.hasNext()) {
                Particle part = it.next();
                
                // Si la particule est morte
                if (part.isDead()) {
                    it.remove(); // On l'enlève de l'équipe perdante
                    
                    // Elle rejoint l'équipe adverse (simple bascule 0 <-> 1 pour 2 joueurs)
                    int newTeamId = (i == 0) ? 1 : 0;
                    part.convertTo(newTeamId);
                    convertedParticles.add(part);
                }
                else {
                    // Régénération passive si pas de combat (Optionnel)
                    part.heal(1);
                }
            }
        }
        
        // ÉTAPE C : Réaffectation des convertis
        for (Particle p : convertedParticles) {
            players[p.getPlayerId()].addParticle(p);
        }
    }
    
    public void update() {
        gradientCalcul();
        moveParticles();
        resolveCombat();
        
        // IA Basique pour le joueur Vert (il bouge au hasard pour tester)
        moveBot();
    }
    
    private void moveBot() {
        // Le joueur Vert (Index 1) bouge un peu son curseur
        Player bot = players[1];
        Random r = new Random();
        if (r.nextInt(100) < 5) { // 5% de chance de bouger
             int dx = r.nextInt(21) - 10;
             int dy = r.nextInt(21) - 10;
             setCursor(1, bot.getCursorX() + dx, bot.getCursorY() + dy);
        }
    }
    
    // --- Helpers ---
    private void addBorders() {
        for (int x = 0; x < width; x++) {
            setObstacle(x, 0, true);
            setObstacle(x, height - 1, true);
        }
        for (int y = 0; y < height; y++) {
            setObstacle(0, y, true);
            setObstacle(width - 1, y, true);
        }
    }

    private void clearAreaAroundCursor(Player p) {
        int r = 10;
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) {
                setObstacle(x, y, false);
            }
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    
    // Modifié pour supporter plusieurs joueurs (par défaut joueur 0 pour l'UI)
    public int getCursorX() { return players[0].getCursorX(); }
    public int getCursorY() { return players[0].getCursorY(); }
    
    // AJOUT : Méthode de compatibilité pour LiquidWarApp (contrôle joueur 0)
    public void setCursor(int x, int y) {
        setCursor(0, x, y);
    }
    
    // Surcharge pour contrôler un joueur spécifique
    public void setCursor(int playerId, int x, int y) { 
        if (playerId < 0 || playerId >= players.length) return;
        
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        
        if (isObstacle(safeX, safeY)) return;

        players[playerId].setCursor(safeX, safeY); 
    }
    
    // Compatibilité pour GameView (renvoie le joueur principal rouge)
    public Player getPlayer() { return players[0]; }
    public Player[] getAllPlayers() { return players; }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    public int getDistance(int playerId, int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return Integer.MAX_VALUE;
        return distances[playerId][y * width + x];
    }
    
    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }
}