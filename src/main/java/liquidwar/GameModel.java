package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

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

    // CONSTRUCTEUR FUSIONNÉ : mapName (Toi) + isMulti/seed (Lui)
    public GameModel(int width, int height, String mapName, int numPlayers, boolean isMulti, int seed) {
        this.width = width; this.height = height;
        
        // On passe le nom de la map ET la seed
        this.map = new GameMap(width, height, mapName, seed);
        
        this.distances = new int[numPlayers][width * height]; 
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];
        this.physicsSystem = new PhysicsSystem();
        this.players = new Player[numPlayers];
        
    
        Random rng = new Random(seed);
        
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF00FFFF, 0xFFFFFF00}; // Rouge, Vert, Bleu, Jaune
        int[][] starts = {{width/4, height/4}, {3*width/4, 3*height/4}, {3*width/4, height/4}, {width/4, 3*height/4}};

        for (int i = 0; i < numPlayers; i++) {
            int targetX = starts[i % 4][0];
            int targetY = starts[i % 4][1];
            if (map.isObstacle(targetX, targetY)) {
                int[] safe = findSafeSpawn(targetX, targetY);
                targetX = safe[0];
                targetY = safe[1];
            }

            this.players[i] = new Player(i, colors[i % 4], targetX, targetY);
            
            if (!isMulti && i > 0) players[i].setStrategy(new StandardBotStrategy());
        }
        
        boolean[] occ = new boolean[width * height];
        for (Player p : players) {
            p.spawnSafeParticlesDeterminist(numPlayers > 2 ? 1500 : 2000, width, height, map.getRawData(), occ, rng);
        }
    }

    private int[] findSafeSpawn(int startX, int startY) {
        int radius = 1;
        int maxRadius = Math.max(width, height);

        while (radius < maxRadius) {
            for (int y = startY - radius; y <= startY + radius; y++) {
                for (int x = startX - radius; x <= startX + radius; x++) {
                    if (x >= 0 && x < width && y >= 0 && y < height) {
                        if (!map.isObstacle(x, y)) {
                            return new int[]{x, y}; // Trouvé !
                        }
                    }
                }
            }
            radius += 10;
        }
        return new int[]{startX, startY};
    }

  
   public void update() {
        if (gameOver) return;
        rebuildOccupancy();
        gradientCalcul();
        physicsSystem.update(this); 
        reconcileTeams();    // gère les particules mortes et les conversions
        for (Player p : players) p.think(this);
        checkVictory();
    }


    private void gradientCalcul() {
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < players.length; i++) {
            final int idx = i;
            threads.add(Thread.ofVirtual().start(() -> {
                distances[idx] = CalculGradient.calculer(width, height, map.getRawData(), players[idx].getCursorX(), players[idx].getCursorY());
            }));
        }
        threads.forEach(t -> { try { t.join(); } catch (Exception ignored) {} });
    }

    // gère les particules mortes et les conversions
    private void reconcileTeams() {
        List<Particle> conv = new ArrayList<>();
        for (int i = 0; i < players.length; i++) {
            var it = players[i].getParticles().iterator();
            while(it.hasNext()) {
                Particle p = it.next();
                if (p.isDead()) {
                    it.remove();
                    
                    // appel à findkiller pour déterminer le tueur
                    int killerId = findKiller(p.getX(), p.getY(), i);
                    p.convertTo(killerId);
                    
                    conv.add(p);
                }
                else p.heal(1);
            }
        }
        // ajouter les particules converties
        conv.forEach(p -> players[p.getPlayerId()].addParticle(p));
    }

    // trouve l'attaquant le plus proche autour de la particule morte, pour bien convertir
    private int findKiller(int x, int y, int victimId) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int nx = x + dx;
                int ny = y + dy;
                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    int neighborOwner = ownerMap[ny * width + nx];
                    //si y'a une autre particule que la notre, c'est lui le tueur
                    if (neighborOwner != -1 && neighborOwner != victimId) {
                        return neighborOwner;
                    }
                }
            }
        }
        
        return (victimId + 1) % players.length;
    }


    private void rebuildOccupancy() {
        Arrays.fill(ownerMap, -1); Arrays.fill(particleAt, null);
        for (int t = 0; t < players.length; t++) {
            for (Particle p : players[t].getParticles()) {
                int idx = p.getY() * width + p.getX();
                ownerMap[idx] = t; particleAt[idx] = p;
            }
        }
    }

    private void checkVictory() {
        int alive = 0, last = -1;
        for (int i = 0; i < players.length; i++) if (!players[i].getParticles().isEmpty()) { alive++; last = i; }
        if (alive <= 1 && compterParticules() > 0) { gameOver = true; winnerId = last; }
    }

    
    // Getters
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
    if (id < 0 || id >= players.length) return;

    int nx = Math.max(0, Math.min(x, width - 1));
    int ny = Math.max(0, Math.min(y, height - 1));

    // ⛔ INTERDIT d'aller dans un mur
    if (map.isObstacle(nx, ny)) return;

    players[id].setCursor(nx, ny);
}
    public int compterParticules() { return Arrays.stream(players).mapToInt(p -> p.getParticles().size()).sum(); }
    public long calculerEnergieTotale() { return 0; } 
}