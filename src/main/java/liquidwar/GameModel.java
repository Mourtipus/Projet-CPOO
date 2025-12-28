package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;


public class GameModel {
    private final int width;
    private final int height;
    
    private final boolean[] obstacles;
    private final int[][] distances; 

    
    // Carte pour détecter qui occupe quelle case (pour la bagarre)
    private final int[] ownerMap; 
    // Quelle particule exacte est sur quelle case ?
    private final Particle[] particleAt;

    private final int seed;
   public static final int ENERGIE_MIN = 20;  // Seuil pour mourir/être converti
    public static final int ENERGIE_MAX = 100; // Plafond (on ne peut pas avoir plus)
    public static final int VOL = 10;          // Dégâts d'une attaque
    public static final int DON = 5;

    // Tableau de joueurs
    private final Player[] players;
   


    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];

        
        // On initialise 2 joueurs
        this.players = new Player[2];
        this.players[0] = new Player(0, 0xFFFF0000, width/4, height/2);      // Rouge
        this.players[1] = new Player(1, 0xFF00FF00, (width/4)*3, height/2);  // Vert Lime
        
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

    public long calculerEnergieTotale() {
        long total = 0;
        for (Player p : players) {
            for (Particle part : p.getParticles()) {
                total += part.getLife();
            }
        }
        return total;
    }

    public void update() {
        // 1. On remplit la carte pour savoir où sont les gens (Sécurité)
        rebuildOccupancyAndValidate();
        
        // 2. Calcul du gradient (T-007) via la classe externe
        gradientCalcul();
        
        // 3. Logique Mouvement + Combat (T-004 + T-010)
        mettreAJourParticules();
        
        // 4. Gestion des morts et conversions (T-010 suite)
        reconcileTeams(); 
        moveBot();
    }

    // --- 1. CALCUL DES GRADIENTS ---
   private void gradientCalcul() {
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            
            
            this.distances[i] = CalculGradient.calculer(
                width, 
                height, 
                obstacles, 
                p.getCursorX(), 
                p.getCursorY()
            );
        }
    }


    private void mettreAJourParticules() {
        // Phase 1 : CALCUL (Lecture seule, sans modification de la carte)
        calculerIntentions();

        // Phase 2 : RÉSOLUTION (Écriture et déplacements effectifs)
        resoudreDeplacements();
    }
    
   private void calculerIntentions() {
        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};

        for (int idJoueur = 0; idJoueur < players.length; idJoueur++) {
            int[] gradient = distances[idJoueur];
            Player joueur = players[idJoueur];

            for (Particle p : joueur.getParticles()) {
                p.setProchainePosition(-1); // Par défaut: on reste

                int x = p.getX();
                int y = p.getY();
                int idx = y * width + x;
                
                int distActuelle = gradient[idx];
                if (distActuelle == 0 || distActuelle == Integer.MAX_VALUE) continue;

                int bestIdx = -1;
                int minGrad = Integer.MAX_VALUE;
                
                // On cherche la meilleure case (Mouvement OU Attaque)
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    
                    int nIdx = ny * width + nx;
                    if (obstacles[nIdx]) continue;
                    
                    int distVoisin = gradient[nIdx];
                    
                    // Logique T-010 COMBAT :
                    // On regarde qui est sur la case voisine
                    int occupantId = ownerMap[nIdx];
                    boolean estEnnemi = (occupantId != -1 && occupantId != idJoueur);
                    boolean estVide = (occupantId == -1);
                    
                    // On veut aller vers le gradient le plus faible
                    // Si c'est vide -> Mouvement
                    // Si c'est ennemi -> Attaque (C'est aussi une intention valide !)
                    
                    if (estVide || estEnnemi) {
                         // On privilégie la descente du gradient
                         if (distVoisin < minGrad) {
                             minGrad = distVoisin;
                             bestIdx = nIdx;
                         }
                         // Si égalité de gradient, on peut favoriser l'attaque (optionnel)
                         else if (distVoisin == minGrad && estEnnemi) {
                             bestIdx = nIdx;
                         }
                    }
                }
                
                if (bestIdx != -1) {
                    p.setProchainePosition(bestIdx);
                }
            }
        }
    }

    private void resoudreDeplacements() {
        for (Player joueur : players) {
            for (Particle p : joueur.getParticles()) {
                int cible = p.getProchainePosition();
                if (cible == -1) continue;
                
                int occupantCible = ownerMap[cible];
                
                // CAS 1 : La case est vide -> DÉPLACEMENT (T-004)
                if (occupantCible == -1) {
                    // Libérer l'ancienne
                    int oldIdx = p.getY() * width + p.getX();
                    ownerMap[oldIdx] = -1;
                    particleAt[oldIdx] = null;
                    
                    // Occuper la nouvelle
                    ownerMap[cible] = joueur.getId();
                    particleAt[cible] = p;
                    
                    p.setX(cible % width);
                    p.setY(cible / width);
                }
                // CAS 2 : La case est occupée par un ennemi -> ATTAQUE (T-010)
                else if (occupantCible != joueur.getId()) {
                    Particle ennemi = particleAt[cible];
                    if (ennemi != null) {
                        // On vole de l'énergie (T-009 règles)
                        int vol = Math.min(VOL, ennemi.getLife());
                        ennemi.takeDamage(vol);
                        p.heal(vol);
                        // On ne bouge pas, on reste sur notre case pour taper
                    }
                }
                // CAS 3 : Occupée par un ami -> TRANSFERT (T-011, à faire plus tard)
            }
        }
    }

    // Gestion des morts et conversions (T-010)
    private void reconcileTeams() {
        List<Particle> convertis = new ArrayList<>();
        
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            var it = p.getParticles().iterator();
            
            while(it.hasNext()) {
                Particle part = it.next();
                
                if (part.isDead()) {
                    // 1. Mort et Conversion (Comme ton ami)
                    it.remove(); 
                    int newTeam = (i == 0) ? 1 : 0;
                    part.convertTo(newTeam);
                    convertis.add(part);
                    
                    // Mise à jour map
                    int idx = part.getY() * width + part.getX();
                    ownerMap[idx] = newTeam;
                } else {
                    
                    part.heal(1); 
                }
            }
        }
        
        // Réinjection des convertis
        for (Particle p : convertis) {
            players[p.getPlayerId()].addParticle(p);
        }
    }

    // --- UTILITAIRES ---
    
    private void moveBot() {
        Player bot = players[1];
        Random r = new Random();
        if (r.nextInt(100) < 5) {
             int dx = r.nextInt(21) - 10;
             int dy = r.nextInt(21) - 10;
             setCursor(1, bot.getCursorX() + dx, bot.getCursorY() + dy);
        }
    }

    private void rebuildOccupancyAndValidate() {
        Arrays.fill(ownerMap, -1);
        Arrays.fill(particleAt, null);
        for (int team = 0; team < players.length; team++) {
            for (Particle part : players[team].getParticles()) {
                int idx = part.getY() * width + part.getX();
                // Si collision (ne devrait pas arriver avec T-004), le dernier gagne
                ownerMap[idx] = team;
                particleAt[idx] = part;
            }
        }
    }

    private void addBorders() {
        for (int x = 0; x < width; x++) { setObstacle(x, 0, true); setObstacle(x, height - 1, true); }
        for (int y = 0; y < height; y++) { setObstacle(0, y, true); setObstacle(width - 1, y, true); }
    }
    
    private void clearAreaAroundCursor(Player p) {
        int r = 10;
        int cx = p.getCursorX(); int cy = p.getCursorY();
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) setObstacle(x, y, false);
        }
    }

    // Getters / Setters UI
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getCursorX() { return players[0].getCursorX(); }
    public int getCursorY() { return players[0].getCursorY(); }
    public void setCursor(int x, int y) { setCursor(0, x, y); }
    public void setCursor(int playerId, int x, int y) { 
        if (playerId < 0 || playerId >= players.length) return;
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        if (!isObstacle(safeX, safeY)) players[playerId].setCursor(safeX, safeY); 
    }
    public Player[] getAllPlayers() { return players; }
    public Player getPlayer() { return players[0]; }
    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    public int getDistance(int playerId, int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return Integer.MAX_VALUE;
        return distances[playerId][y * width + x];
    }
    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) obstacles[y * width + x] = val;
    }
}