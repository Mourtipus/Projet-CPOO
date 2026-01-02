package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class GameModel {
    private final int width;
    private final int height;
    
    // Données
    private final GameMap map; 
    private final int[][] distances; 
    private final int[] ownerMap; 
    private final Particle[] particleAt;
    private final Player[] players;

    // Système Physique
    private final PhysicsSystem physicsSystem; 

    // Constantes
    public static final int ENERGIE_MIN = 20;  
    public static final int ENERGIE_MAX = 100; 
    public static final int VOL = 10;           
    public static final int DON = 10;          

    // État
    private boolean gameOver = false;
    private int winnerId = -1;
    
    // Métriques
    private long metricGradient = 0;
    private long metricTotalLogic = 0;

    /**
     * Constructeur Ultime : Gère Map Custom ET Nombre de joueurs variable
     */
    public GameModel(int width, int height, String mapName, int numPlayers) {
        this.width = width;
        this.height = height;
        
        // 1. Chargement Map (Ta version)
        this.map = new GameMap(width, height, mapName);
        
        // 2. Initialisation Tableaux
        this.distances = new int[numPlayers][width * height]; // Important : taille dynamique selon joueurs
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];
        
        // 3. Système Physique
        this.physicsSystem = new PhysicsSystem();
        
        // 4. Configuration des Joueurs (La version de ton ami adaptée)
        this.players = new Player[numPlayers];
        
        // Couleurs : Rouge, Vert, Bleu, Jaune
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00}; 
        int[][] startPos = {
            {width / 4, height / 4},     // J0: Haut-Gauche
            {3 * width / 4, 3 * height / 4}, // J1: Bas-Droite
            {3 * width / 4, height / 4}, // J2: Haut-Droite
            {width / 4, 3 * height / 4}  // J3: Bas-Gauche
        };

        for (int i = 0; i < numPlayers; i++) {
            PlayerBuilder builder = new PlayerBuilder()
                    .withId(i)
                    .withColor(colors[i % colors.length])
                    .atPosition(startPos[i % 4][0], startPos[i % 4][1]);
            
            // Logique Bot :
            // - Si on est 2 joueurs : J1 est un bot (Mode Solo)
            // - Si on est > 2 joueurs : Tout le monde est humain (Mode Multi Local)
            if (numPlayers == 2 && i == 1) {  
                builder.withStrategy(new StandardBotStrategy()); 
            }
            
            this.players[i] = builder.build();
        }
        
        // 5. Spawn
        placerJoueursAleatoirement();
        // On réduit un peu les particules si on est 4 pour que ça reste fluide
        int particlesPerPlayer = (numPlayers > 2) ? 1500 : 2000;
        initializeParticles(particlesPerPlayer);
    }

    public void initializeParticles(int count) {
        boolean[] occGlobal = new boolean[width * height];
        boolean[] obstaclesArray = map.getRawData();
        for (Player p : players) {
            p.spawnSafeParticles(count, width, height, obstaclesArray, occGlobal);
        }
    }

    public void update() {
        if (gameOver) return;
        long tStart = System.nanoTime();

        rebuildOccupancyAndValidate();
        
        long t0 = System.nanoTime();
        gradientCalcul(); // Utilise tes Virtual Threads
        this.metricGradient = System.nanoTime() - t0;
        
        physicsSystem.update(this); // Utilise ton moteur parallèle
        
        reconcileTeams(); 
        
        for (Player p : players) p.think(this);
        
        checkVictoryState();
        
        this.metricTotalLogic = System.nanoTime() - tStart;
    }

    private void gradientCalcul() {
        var threads = new java.util.ArrayList<Thread>();
        boolean[] obstaclesArray = map.getRawData();
        for (int i = 0; i < players.length; i++) {
            final int index = i;
            Player p = players[index];
            Thread t = Thread.ofVirtual().start(() -> {
                this.distances[index] = CalculGradient.calculer(
                    width, height, obstaclesArray, p.getCursorX(), p.getCursorY()
                );
            });
            threads.add(t);
        }
        for (Thread t : threads) { try { t.join(); } catch (InterruptedException e) { return; } }
    }

    private void reconcileTeams() {
        var convertis = new java.util.ArrayList<Particle>();
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            var it = p.getParticles().iterator();
            while(it.hasNext()) {
                Particle part = it.next();
                if (part.isDead()) {
                    it.remove(); 
                    // Logique Multi : On passe à l'équipe suivante (simplifié) ou aléatoire
                    // Ici : i+1 (cyclique) pour éviter que J0 récupère tout
                    int newTeam = (i + 1) % players.length;
                    part.convertTo(newTeam);
                    convertis.add(part);
                    ownerMap[part.getY() * width + part.getX()] = newTeam;
                } else {
                    part.heal(1); 
                }
            }
        }
        for (Particle p : convertis) players[p.getPlayerId()].addParticle(p);
    }

    // ... (Le reste est identique à ta version propre : rebuildOccupancy, placerJoueurs, checkVictory...) ...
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

    private void placerJoueursAleatoirement() {
        Random rng = new Random();
        for (Player p : players) {
            int x, y;
            int tentatives = 0;
            do {
                x = rng.nextInt(width);
                y = rng.nextInt(height);
                tentatives++;
            } while (isObstacle(x, y) && tentatives < 1000);
            p.setCursor(x, y);
        }
    }

    private void checkVictoryState() {
        int playersAlive = 0;
        int lastId = -1;
        for (int i = 0; i < players.length; i++) {
            if (!players[i].getParticles().isEmpty()) {
                playersAlive++;
                lastId = i;
            }
        }
        
        if (playersAlive <= 1 && compterParticules() > 0) {
            gameOver = true;
            winnerId = lastId;
        }
    }

    // --- ACCESSEURS (Identiques) ---
    public int[][] getDistances() { return distances; }
    public int[] getOwnerMap() { return ownerMap; }
    public Particle[] getParticleAt() { return particleAt; }
    public GameMap getMap() { return map; }
    public Player[] getAllPlayers() { return players; }
    public Player getPlayer(int id) { return players[id]; }

    public boolean isObstacle(int x, int y) { return map.isObstacle(x, y); }
    public void setObstacle(int x, int y, boolean val) { map.set(x, y, val); }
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
        if (!map.isObstacle(safeX, safeY)) players[playerId].setCursor(safeX, safeY); 
    }

    public double getMsGradient() { return metricGradient / 1_000_000.0; }
    public double getMsTotal() { return metricTotalLogic / 1_000_000.0; }
    // Bouchons pour la vue
    public double getMsIntentions() { return 0.0; } 
    public double getMsDeplacements() { return 0.0; }
    
    public long calculerEnergieTotale() { return Arrays.stream(players).flatMap(p -> p.getParticles().stream()).mapToLong(Particle::getLife).sum(); }
    public int compterParticules() { return Arrays.stream(players).mapToInt(p -> p.getParticles().size()).sum(); }
}