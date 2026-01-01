package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javafx.scene.paint.Color;
//pour le multithread
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.Collections;
public class GameModel {
    private final int width;
    private final int height;
    
    private final boolean[] obstacles;
    private final int[][] distances; 
    
    private final int[] ownerMap; 
    private final Particle[] particleAt;
    private final int seed;
    
    public static final int ENERGIE_MIN = 20;  
    public static final int ENERGIE_MAX = 100; 
    public static final int VOL = 10;          
    public static final int DON = 5;           // Montant du transfert (T-011)

    private final Player[] players;

    // --- T-014 : ÉTAT DE LA PARTIE ---
    private boolean gameOver = false;
    private int winnerId = -1;
    private long metricGradient = 0;
    private long metricIntentions = 0;
    private long metricDeplacements = 0;
    private long metricTotalLogic = 0;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.distances = new int[2][width * height]; 
        
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];
        
        this.players = new Player[2];
        
        // 0xFFFF0000 = Rouge, 0xFF00FF00 = Vert Lime
        this.players[0] = new PlayerBuilder()
                .withId(0)
                .withColor(0xFFFF0000) // Rouge
                .atPosition(width / 4, height / 2)
                .build();

        // Joueur 1 : Vert, Bot Standard
        this.players[1] = new PlayerBuilder()
                .withId(1)
                .withColor(0xFF00FF00) // Vert
                .atPosition((width / 4) * 3, height / 2)
                .withStrategy(new StandardBotStrategy()) // On lui greffe son cerveau ici !
                .build();
        
        this.seed = new Random().nextInt();
        
        generateMap(); 
        placerJoueursAleatoirement();
        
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
        for (Player p : players) clearAreaAroundCursor(p);
    }
    
    public long calculerEnergieTotale() {
        return Arrays.stream(players)
                     .flatMap(p -> p.getParticles().stream()) // On met toutes les particules dans un seul flux
                     .mapToLong(Particle::getLife)            // On récupère la vie de chacune
                     .sum();                                  // On somme le tout
    }
    public int compterParticules() {
        return Arrays.stream(players)
                     .mapToInt(p -> p.getParticles().size())
                     .sum();
    }

    public void update() {
        if (gameOver) return;

        long tStart = System.nanoTime();

        rebuildOccupancyAndValidate();
        
        // Chrono Gradient
        long t0 = System.nanoTime();
        gradientCalcul();
        long t1 = System.nanoTime();
        this.metricGradient = t1 - t0;
        
        // Chrono Intentions
        calculerIntentions();
        long t2 = System.nanoTime();
        this.metricIntentions = t2 - t1;
        
        // Chrono Déplacements + Combat
        resoudreDeplacements();
        long t3 = System.nanoTime();
        this.metricDeplacements = t3 - t2;
        
        reconcileTeams(); 
        moveBot();
        checkVictoryState();
        for (Player p : players) {
    p.think(this);
}
        
        // Chrono Total
        long tEnd = System.nanoTime();
        this.metricTotalLogic = tEnd - tStart;
    }

    public double getMsGradient() { return metricGradient / 1_000_000.0; }
    public double getMsIntentions() { return metricIntentions / 1_000_000.0; }
    public double getMsDeplacements() { return metricDeplacements / 1_000_000.0; }
    public double getMsTotal() { return metricTotalLogic / 1_000_000.0; }

    private void checkVictoryState() {
        int c0 = players[0].getParticles().size();
        int c1 = players[1].getParticles().size();

        if (c0 == 0) {
            gameOver = true;
            winnerId = 1; // Vert gagne
        } else if (c1 == 0) {
            gameOver = true;
            winnerId = 0; // Rouge gagne
        }
    }

    private void gradientCalcul() {
        List<Thread> threads = new ArrayList<>();

        // 1. Lancement des tâches (Slide 124 : Thread.ofVirtual().start())
        for (int i = 0; i < players.length; i++) {
            final int index = i; // Variable "effectivement finale" pour la lambda
            Player p = players[index];

            // On crée et démarre immédiatement un thread virtuel
            Thread t = Thread.ofVirtual().start(() -> {
                // Chaque thread fait un calcul de gradient
                this.distances[index] = CalculGradient.calculer(
                    width, height, obstacles, p.getCursorX(), p.getCursorY()
                );
            });
            
            threads.add(t);
        }

        // 2. Attente de la fin des calculs (Slide 77 : t.join())
        // Cela garantit la relation "arrivé-avant" : le thread principal verra les résultats
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                // Gestion propre de l'interruption (Slide 104)
                // On rétablit le statut interrompu et on quitte
                Thread.currentThread().interrupt(); 
                return;
            }
        }
        
        // Ici, tous les calculs sont finis et visibles.
    }

    private void placerJoueursAleatoirement() {
        Random rng = new Random();
        
        for (Player p : players) {
            int x, y;
            int tentatives = 0;
            
            // On cherche une case vide
            do {
                x = rng.nextInt(width);
                y = rng.nextInt(height);
                tentatives++;
            } while (isObstacle(x, y) && tentatives < 1000);
            
            // On valide la position
            p.setCursor(x, y);
        }
    }

    private void mettreAJourParticules() {
        calculerIntentions();
        resoudreDeplacements();
    }
    
    // --- CŒUR DU SYSTÈME (T-004 + T-010 + T-011) ---
    private void calculerIntentions() {
        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        for (int idJoueur = 0; idJoueur < players.length; idJoueur++) {
            int[] gradient = distances[idJoueur];
            Player joueur = players[idJoueur];
            for (Particle p : joueur.getParticles()) {
                p.setProchainePosition(-1); 
                int x = p.getX();
                int y = p.getY();
                int idx = y * width + x;
                
                int distActuelle = gradient[idx];
                if (distActuelle == 0 || distActuelle == Integer.MAX_VALUE) continue;

                // 1. D'abord, on cherche le gradient MINIMUM parmi les voisins (Direction Principale)
                int minGrad = Integer.MAX_VALUE;
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height && !obstacles[ny * width + nx]) {
                        minGrad = Math.min(minGrad, gradient[ny * width + nx]);
                    }
                }
                
                if (minGrad == Integer.MAX_VALUE) continue; // Bloqué

                // 2. On classe les voisins selon les priorités du sujet
                // Priorité 1 : Principale Libre
                // Priorité 2 : Bonne Libre
                // Priorité 3 : Acceptable Libre
                // Priorité 4 : Principale Ennemi (Attaque)
                // Priorité 5 : Bonne Ennemi (Attaque)
                // Priorité 6 : Principale Ami (Transfert T-011)
                
                int cand1 = -1; 
                int cand2 = -1; int distCand2 = Integer.MAX_VALUE;
                int cand3 = -1;
                int cand4 = -1;
                int cand5 = -1;
                int cand6 = -1;

                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    
                    int nIdx = ny * width + nx;
                    if (obstacles[nIdx]) continue;
                    
                    int g = gradient[nIdx];
                    int occ = ownerMap[nIdx];
                    
                    boolean estVide = (occ == -1);
                    boolean estEnnemi = (occ != -1 && occ != idJoueur);
                    boolean estAmi = (occ == idJoueur);
                    
                    boolean isPrincipal = (g == minGrad);
                    boolean isBon = (g < distActuelle);
                    boolean isAcceptable = (g == distActuelle);
                    
                    // Prio 1
                    if (isPrincipal && estVide && cand1 == -1) cand1 = nIdx;
                    
                    // Prio 2 (on prend le meilleur des bons)
                    if (isBon && estVide) {
                        if (g < distCand2) { distCand2 = g; cand2 = nIdx; }
                    }
                    
                    // Prio 3
                    if (isAcceptable && estVide && cand3 == -1) cand3 = nIdx;
                    
                    // Prio 4
                    if (isPrincipal && estEnnemi && cand4 == -1) cand4 = nIdx;
                    
                    // Prio 5
                    if (isBon && estEnnemi && cand5 == -1) cand5 = nIdx;
                    
                    // Prio 6 (Transfert T-011)
                    if (isPrincipal && estAmi && cand6 == -1) cand6 = nIdx;
                }
                
                // Sélection finale (Cascade)
                int best = -1;
                if (cand1 != -1) best = cand1;
                else if (cand2 != -1) best = cand2;
                else if (cand3 != -1) best = cand3;
                else if (cand4 != -1) best = cand4;
                else if (cand5 != -1) best = cand5;
                else if (cand6 != -1) best = cand6; // On vise un ami !
                
                if (best != -1) p.setProchainePosition(best);
            }
        }
    }

    // Dans GameModel.java

    private void resoudreDeplacements() {
        // 1. On met tout le monde dans le même sac
        List<Particle> toutesLesParticules = new ArrayList<>();
        for (Player p : players) {
            toutesLesParticules.addAll(p.getParticles());
        }

        // 2. LA CLÉ DE L'ÉQUITÉ : On mélange l'ordre de passage !
        // Ainsi, statistiquement, c'est toi qui joueras en premier 50% du temps
        // et l'IA 50% du temps.
        java.util.Collections.shuffle(toutesLesParticules);

        // 3. On traite les déplacements
        for (Particle p : toutesLesParticules) {
            int cible = p.getProchainePosition();
            if (cible == -1) continue;
            
            int occupantCible = ownerMap[cible];
            int myId = p.getPlayerId(); // On récupère l'ID via la particule directement
            
            // CAS 1 : La case est vide -> DÉPLACEMENT
            if (occupantCible == -1) {
                int oldIdx = p.getY() * width + p.getX();
                ownerMap[oldIdx] = -1;
                particleAt[oldIdx] = null;
                
                ownerMap[cible] = myId;
                particleAt[cible] = p;
                
                p.setX(cible % width);
                p.setY(cible / width);
            }
            // CAS 2 : La case est occupée par un ennemi -> ATTAQUE
            else if (occupantCible != myId) {
                Particle ennemi = particleAt[cible];
                if (ennemi != null) {
                    int vol = Math.min(VOL, ennemi.getLife());
                    ennemi.takeDamage(vol);
                    p.heal(vol);
                }
            }
            // CAS 3 : Occupée par un ami -> TRANSFERT
            else if (occupantCible == myId) {
                Particle ami = particleAt[cible];
                if (ami != null && p.getLife() > ENERGIE_MIN && ami.getLife() < ENERGIE_MAX) {
                    int dispo = p.getLife() - ENERGIE_MIN;
                    int besoin = ENERGIE_MAX - ami.getLife();
                    int transfert = Math.min(DON, Math.min(dispo, besoin));
                    
                    if (transfert > 0) {
                        p.takeDamage(transfert);
                        ami.heal(transfert);
                    }
                }
            }
        }
    }

    private void reconcileTeams() {
        List<Particle> convertis = new ArrayList<>();
        
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            var it = p.getParticles().iterator();
            
            while(it.hasNext()) {
                Particle part = it.next();
                
                if (part.isDead()) {
                    it.remove(); 
                    int newTeam = (i == 0) ? 1 : 0;
                    part.convertTo(newTeam);
                    convertis.add(part);
                    
                    int idx = part.getY() * width + part.getX();
                    ownerMap[idx] = newTeam;
                } else {
                    part.heal(1); 
                }
            }
        }
        
        for (Particle p : convertis) {
            players[p.getPlayerId()].addParticle(p);
        }
    }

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

    // --- Getters Ticket 14 ---
    public boolean isGameOver() { return gameOver; }
    public int getWinnerId() { return winnerId; }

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