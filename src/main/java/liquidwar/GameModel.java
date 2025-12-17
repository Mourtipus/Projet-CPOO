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
    private static final int ENERGIE_MIN = 20;
private static final int ENERGIE_MAX = 100;
private static final int VOL = 10;   // attaque
private static final int DON = 5;    // transfert

    // NOUVEAU : Tableau de joueurs
    private final Player[] players;
    private final Particle[] particleAt;


    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.densityMap = new int[width * height];
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];

        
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
        boolean[] occGlobal = new boolean[width * height];
for (Player p : players) {
    p.spawnSafeParticles(2000, width, height, obstacles, occGlobal);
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
    final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
    final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};

    for (int team = 0; team < players.length; team++) {
        int[] grad = distances[team];

        for (Particle me : players[team].getParticles()) {
            int x = me.getX();
            int y = me.getY();
            int here = y * width + x;

            int current = grad[here];
            if (current == 0 || current == Integer.MAX_VALUE) continue;

            // 1) distance minimale parmi les voisins (définit les "directions principales")
            int minNeighbor = Integer.MAX_VALUE;
            for (int k = 0; k < 8; k++) {
                int nx = x + dx[k], ny = y + dy[k];
                if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                int nIdx = ny * width + nx;
                if (obstacles[nIdx]) continue;
                minNeighbor = Math.min(minNeighbor, grad[nIdx]);
            }
            if (minNeighbor == Integer.MAX_VALUE) continue;

            // Candidats
            int principalFreeIdx = -1;
            int goodFreeIdx = -1;
            int goodFreeDist = Integer.MAX_VALUE;
            int acceptableFreeIdx = -1;

            int principalEnemyIdx = -1;
            int goodEnemyIdx = -1;
            int principalAllyIdx = -1;

            for (int k = 0; k < 8; k++) {
                int nx = x + dx[k], ny = y + dy[k];
                if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;

                int nIdx = ny * width + nx;
                if (obstacles[nIdx]) continue;

                int dist = grad[nIdx];
                int occ = ownerMap[nIdx]; // -1 vide, sinon team

                boolean principal = (dist == minNeighbor);
                boolean good = (dist < current);
                boolean acceptable = (dist == current);

                // 1) principal libre
                if (principal && occ == -1 && principalFreeIdx == -1) {
                    principalFreeIdx = nIdx;
                }

                // 2) bonne direction libre (on prend la meilleure dist)
                if (good && occ == -1) {
                    if (dist < goodFreeDist) {
                        goodFreeDist = dist;
                        goodFreeIdx = nIdx;
                    }
                }

                // 3) acceptable libre (première trouvée)
                if (acceptable && occ == -1 && acceptableFreeIdx == -1) {
                    acceptableFreeIdx = nIdx;
                }

                // 4) principal occupé par ennemi
                if (principal && occ != -1 && occ != team && principalEnemyIdx == -1) {
                    principalEnemyIdx = nIdx;
                }

                // 5) bonne direction occupée par ennemi
                if (good && occ != -1 && occ != team && goodEnemyIdx == -1) {
                    goodEnemyIdx = nIdx;
                }

                // 6) principal occupé par allié
                if (principal && occ == team && principalAllyIdx == -1) {
                    principalAllyIdx = nIdx;
                }
            }

            // appliquer règles 1..7
            if (principalFreeIdx != -1) {
                moveTo(team, me, here, principalFreeIdx);
                continue;
            }
            if (goodFreeIdx != -1) {
                moveTo(team, me, here, goodFreeIdx);
                continue;
            }
            if (acceptableFreeIdx != -1) {
                moveTo(team, me, here, acceptableFreeIdx);
                continue;
            }
            if (principalEnemyIdx != -1) {
                attack(team, me, principalEnemyIdx);
                continue;
            }
            if (goodEnemyIdx != -1) {
                attack(team, me, goodEnemyIdx);
                continue;
            }
            if (principalAllyIdx != -1) {
                transferEnergy(me, principalAllyIdx);
            }
        }
    }
}

private void moveTo(int team, Particle me, int fromIdx, int toIdx) {
    ownerMap[fromIdx] = -1;
    particleAt[fromIdx] = null;

    ownerMap[toIdx] = team;
    particleAt[toIdx] = me;

    me.setX(toIdx % width);
    me.setY(toIdx / width);
}

private void attack(int attackerTeam, Particle attacker, int targetIdx) {
    Particle target = particleAt[targetIdx];
    if (target == null) return;

    int targetTeam = ownerMap[targetIdx];
    if (targetTeam == -1 || targetTeam == attackerTeam) return;

    int taken = Math.min(VOL, target.getLife());
    target.takeDamage(taken);
    attacker.heal(taken); // vole = récupère

    if (target.getLife() <= ENERGIE_MIN) {
    int newTeam = attackerTeam;

    target.convertTo(newTeam);      // change playerId + reset life
    ownerMap[targetIdx] = newTeam;  // la case appartient au nouveau camp
    particleAt[targetIdx] = target; // l’objet reste le même
}

}
private void reconcileTeams() {
    // On reconstruit deux listes en une passe (O(N))
    List<Particle> team0 = new ArrayList<>(players[0].getParticles().size());
    List<Particle> team1 = new ArrayList<>(players[1].getParticles().size());

    for (Particle p : players[0].getParticles()) {
        if (p.getPlayerId() == 0) team0.add(p);
        else team1.add(p);
    }
    for (Particle p : players[1].getParticles()) {
        if (p.getPlayerId() == 1) team1.add(p);
        else team0.add(p);
    }

    players[0].getParticles().clear();
    players[0].getParticles().addAll(team0);

    players[1].getParticles().clear();
    players[1].getParticles().addAll(team1);
}


private void transferEnergy(Particle donor, int allyIdx) {
    Particle ally = particleAt[allyIdx];
    if (ally == null) return;

    if (donor.getLife() <= ENERGIE_MIN) return;
    if (ally.getLife() >= ENERGIE_MAX) return;

    int amount = Math.min(DON, donor.getLife() - ENERGIE_MIN);
    int canReceive = ENERGIE_MAX - ally.getLife();
    int actual = Math.min(amount, canReceive);

    if (actual <= 0) return;

    donor.takeDamage(actual);
    ally.heal(actual);
}


    private void rebuildOccupancyAndValidate() {
    Arrays.fill(ownerMap, -1);
    Arrays.fill(particleAt, null);

    for (int team = 0; team < players.length; team++) {
        for (Particle part : players[team].getParticles()) {
            int x = part.getX();
            int y = part.getY();

            if (x < 0 || x >= width || y < 0 || y >= height) {
                throw new IllegalStateException("Particule hors map: (" + x + "," + y + ")");
            }

            int idx = y * width + x;

            if (obstacles[idx]) {
                throw new IllegalStateException("Particule dans un mur: (" + x + "," + y + ")");
            }

            if (ownerMap[idx] != -1) {
                throw new IllegalStateException("Deux particules sur la même case: (" + x + "," + y + ")");
            }

            ownerMap[idx] = team;
            particleAt[idx] = part;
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
    rebuildOccupancyAndValidate();
    gradientCalcul();
    moveParticles();
    reconcileTeams();  // ✅ après attaques/conversions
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