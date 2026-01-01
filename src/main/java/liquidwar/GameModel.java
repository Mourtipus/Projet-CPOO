package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class GameModel {
    private final int width;
    private final int height;
    
    private final GameMap map; 
    private final int[][] distances; 
    private final int[] ownerMap; 
    private final Particle[] particleAt;
    private final Player[] players;

    private final PhysicsSystem physicsSystem; 

    public static final int ENERGIE_MIN = 20;  
    public static final int ENERGIE_MAX = 100; 
    public static final int VOL = 10;           
    public static final int DON = 10;          

    private boolean gameOver = false;
    private int winnerId = -1;
    
    // On garde juste Gradient et Total pour le debug global, le reste est inutile
    private long metricGradient = 0;
    private long metricTotalLogic = 0;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        
        this.map = new GameMap(width, height);
        this.distances = new int[2][width * height]; 
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];
        
        
        this.physicsSystem = new PhysicsSystem();
        
        this.players = new Player[2];
        this.players[0] = new PlayerBuilder()
                .withId(0)
                .withColor(0xFFFF0000)
                .atPosition(width / 4, height / 2)
                .build();

        this.players[1] = new PlayerBuilder()
                .withId(1)
                .withColor(0xFF00FF00)
                .atPosition((width / 4) * 3, height / 2)
                .withStrategy(new StandardBotStrategy())
                .build();
        
        placerJoueursAleatoirement();
        initializeParticles(2000);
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
        gradientCalcul();
        this.metricGradient = System.nanoTime() - t0;
        
        // Appel au système unique
        physicsSystem.update(this); 
        
        reconcileTeams(); 
        
        for (Player p : players) {
            p.think(this);
        }
        
        checkVictoryState();
        
        this.metricTotalLogic = System.nanoTime() - tStart;
    }

    private void gradientCalcul() {
        List<Thread> threads = new ArrayList<>();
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
                    ownerMap[part.getY() * width + part.getX()] = newTeam;
                } else {
                    part.heal(1); 
                }
            }
        }
        for (Particle p : convertis) players[p.getPlayerId()].addParticle(p);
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
        int c0 = players[0].getParticles().size();
        int c1 = players[1].getParticles().size();
        if (c0 == 0) { gameOver = true; winnerId = 1; }
        else if (c1 == 0) { gameOver = true; winnerId = 0; }
    }

    // --- ACCESSEURS ---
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
    public long calculerEnergieTotale() { return Arrays.stream(players).flatMap(p -> p.getParticles().stream()).mapToLong(Particle::getLife).sum(); }
    public int compterParticules() { return Arrays.stream(players).mapToInt(p -> p.getParticles().size()).sum(); }
}