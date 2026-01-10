package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * GameModel : Version fusionnée pour le support réseau et le choix de map.
 * Utilise une graine (seed) pour garantir le déterminisme entre les instances.
 */
public class GameModel {
    private final int width, height;
    private final GameMap map; 
    private final int[][] distances; 
    private final int[] ownerMap; 
    private final Particle[] particleAt;
    private final Player[] players;
    private final PhysicsSystem physicsSystem; 

    public static final int ENERGIE_MIN = 20, ENERGIE_MAX = 100, VOL = 10, DON = 10;
    private boolean gameOver = false;
    private int winnerId = -1;

    /**
     * CONSTRUCTEUR FUSIONNÉ : mapName pour le choix de carte + isMulti/seed pour le réseau.
     */
    public GameModel(int width, int height, String mapName, int numPlayers, boolean isMulti, int seed) {
        this.width = width; 
        this.height = height;
        
        // On passe le nom de la map ET la seed pour une génération identique
        this.map = new GameMap(width, height, mapName, seed);
        
        this.distances = new int[numPlayers][width * height]; 
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];
        this.physicsSystem = new PhysicsSystem();
        this.players = new Player[numPlayers];
        
        // Random partagé pour les particules (CRUCIAL POUR LE RÉSEAU)
        Random rng = new Random(seed);
        
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF00FFFF, 0xFFFFFF00};
        int[][] starts = {
            {width / 4, height / 4}, 
            {3 * width / 4, 3 * height / 4}, 
            {3 * width / 4, height / 4}, 
            {width / 4, 3 * height / 4}
        };

        for (int i = 0; i < numPlayers; i++) {
            // Utilisation du PlayerBuilder pour créer les instances de Player
            this.players[i] = new PlayerBuilder()
                    .withId(i)
                    .withColor(colors[i % 4])
                    .atPosition(starts[i % 4][0], starts[i % 4][1])
                    .build();
            
            // Bot seulement si PAS multi et pas joueur 0
            if (!isMulti && i > 0) {
                players[i].setStrategy(new StandardBotStrategy());
            }
        }
        
        boolean[] occ = new boolean[width * height];
        for (Player p : players) {
            // Spawn déterministe avec la seed partagée
            p.spawnSafeParticlesDeterminist(numPlayers > 2 ? 1500 : 2000, width, height, map.getRawData(), occ, rng);
        }
    }

    public void update() {
        if (gameOver) return;
        rebuildOccupancy();
        gradientCalcul();
        physicsSystem.update(this); 
        reconcileTeams(); 
        for (Player p : players) {
            p.think(this);
        }
        checkVictory();
    }

    private void gradientCalcul() {
        List<Thread> threads = new ArrayList<>();
        boolean[] obstaclesArray = map.getRawData();
        for (int i = 0; i < players.length; i++) {
            final int idx = i;
            threads.add(Thread.ofVirtual().start(() -> {
                distances[idx] = CalculGradient.calculer(
                    width, height, obstaclesArray, players[idx].getCursorX(), players[idx].getCursorY()
                );
            }));
        }
        for (Thread t : threads) { 
            try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; } 
        }
    }

    private void reconcileTeams() {
        List<Particle> conv = new ArrayList<>();
        for (int i = 0; i < players.length; i++) {
            var it = players[i].getParticles().iterator();
            while(it.hasNext()) {
                Particle p = it.next();
                if (p.isDead()) { 
                    it.remove(); 
                    int nextTeam = (i + 1) % players.length;
                    p.convertTo(nextTeam); 
                    conv.add(p); 
                } else {
                    p.heal(1);
                }
            }
        }
        for (Particle p : conv) players[p.getPlayerId()].addParticle(p);
    }

    private void rebuildOccupancy() {
        Arrays.fill(ownerMap, -1); 
        Arrays.fill(particleAt, null);
        for (int t = 0; t < players.length; t++) {
            for (Particle p : players[t].getParticles()) {
                int idx = p.getY() * width + p.getX();
                ownerMap[idx] = t; 
                particleAt[idx] = p;
            }
        }
    }

    private void checkVictory() {
        int alive = 0, last = -1;
        for (int i = 0; i < players.length; i++) {
            if (!players[i].getParticles().isEmpty()) { 
                alive++; 
                last = i; 
            }
        }
        if (alive <= 1 && compterParticules() > 0) { 
            gameOver = true; 
            winnerId = last; 
        }
    }

    // --- ACCESSEURS ---
    public int[][] getDistances() { return distances; }
    public int[] getOwnerMap() { return ownerMap; }
    public Particle[] getParticleAt() { return particleAt; }
    public GameMap getMap() { return map; }
    public Player[] getAllPlayers() { return players; }
    public Player getPlayer(int id) { return players[id]; }
    public boolean isObstacle(int x, int y) { return map.isObstacle(x, y); }
    public boolean isGameOver() { return gameOver; }
    public int getWinnerId() { return winnerId; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }

    public void setCursor(int id, int x, int y) { 
        if (id >= 0 && id < players.length) {
            int sx = Math.max(0, Math.min(x, width - 1));
            int sy = Math.max(0, Math.min(y, height - 1));
            players[id].setCursor(sx, sy);
        }
    }

    public int compterParticules() { 
        return Arrays.stream(players).mapToInt(p -> p.getParticles().size()).sum(); 
    }
    
    public long calculerEnergieTotale() { 
        return Arrays.stream(players).flatMap(p -> p.getParticles().stream()).mapToLong(Particle::getLife).sum(); 
    }
}