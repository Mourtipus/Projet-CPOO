package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javafx.scene.paint.Color;

public class GameModel {
    private final int width;
    private final int height;
    
    private final boolean[] obstacles;
    private final int[][] distances; 
    private final int[] densityMap;
    
    private final int[] ownerMap;
    private final Particle[] particleMap;
    
    private final int seed;
    private final Player[] players;
    
    private static final int VOL_ENERGIE = 10;
    private static final int SEUIL_CONVERSION = 0;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.densityMap = new int[width * height];
        this.distances = new int[2][width * height];
        
        this.ownerMap = new int[width * height];
        this.particleMap = new Particle[width * height];
        
        this.players = new Player[2];
        this.players[0] = new Player(0, Color.RED, width/4, height/2);
        this.players[1] = new Player(1, Color.LIME, (width/4)*3, height/2);
        
        this.seed = new Random().nextInt();
        
        generateMap();
        
        for (Player p : players) {
            p.spawnSafeParticles(200, width, height, obstacles);
        }
    }

    private void generateMap() {
        Arrays.fill(obstacles, false);
        double scale = 0.02; 
        double threshold = 0.1; 

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double noiseValue = PerlinNoise.noise(x * scale, y * scale, seed);
                if (noiseValue > threshold) setObstacle(x, y, true);
            }
        }
        addBorders();
        for (Player p : players) clearAreaAroundCursor(p);
    }
    
    private void gradientCalcul() {
        for (int i = 0; i < players.length; i++) computeGradientForPlayer(i);
    }
    
    private void computeGradientForPlayer(int playerId) {
        int[] myDistances = distances[playerId];
        Arrays.fill(myDistances, Integer.MAX_VALUE);
        
        Player p = players[playerId];
        int cursorIdx = p.getCursorY() * width + p.getCursorX();
        if (obstacles[cursorIdx]) return;

        myDistances[cursorIdx] = 0;
        int[] queue = new int[width * height];
        int tail = 0, head = 0;
        queue[tail++] = cursorIdx;
        
        //haut,bas,gauche,droite (et diagonales)
        int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        int[] cost = {10, 10, 10, 10, 14, 14, 14, 14};

        while(head != tail){
            int current = queue[head++];
            int cDist = myDistances[current];
            int cx = current % width;
            int cy = current / width;

            for (int k = 0; k < 8; k++) { //à chaque tour de boucle on regarde un voisin
                int nx = cx + dx[k];
                int ny = cy + dy[k];
                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    int neighborIdx = ny * width + nx;
                    int newDist = cDist + cost[k];
                    
                    //on a trouvé un chemin qui n'est pas un mur et qui est plus court, on se déplace donc on met à jour
                    if (!obstacles[neighborIdx] && myDistances[neighborIdx] > newDist) {
                        myDistances[neighborIdx] = newDist;
                        queue[tail++] = neighborIdx;
                    }
                }
            }
        }
    }
    
    private void moveAndAttack() {
        Arrays.fill(densityMap, 0);
        Arrays.fill(ownerMap, -1);
        Arrays.fill(particleMap, null);

        for (Player p : players) {
            for (Particle part : p.getParticles()) {
                 int idx = part.getY() * width + part.getX();
                 if (idx >= 0 && idx < densityMap.length) {
                     densityMap[idx]++;
                     ownerMap[idx] = p.getId();
                     particleMap[idx] = part;
                 }
            }
        }

        int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        int MAX_DENSITY = 5; 

        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            int[] myGradient = distances[i];
            
            for (Particle part : p.getParticles()) {
                int x = part.getX();
                int y = part.getY();
                int idx = y * width + x;
                
                int currentDist = (idx >= 0 && idx < myGradient.length) ? myGradient[idx] : Integer.MAX_VALUE;
                if (currentDist == 0 || currentDist == Integer.MAX_VALUE) continue; //on est au curseur ou elles sont bloqués

                int bestMoveIdx = -1;
                int bestAttackIdx = -1;
                int bestDist = currentDist;

                //parcours des directions
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    int nIdx = ny * width + nx;
                    
                    if (nIdx < 0 || nIdx >= myGradient.length) continue;
                    
                    int dist = myGradient[nIdx];
                    
                    //une meilleure distance a été trouvée
                    if (dist < bestDist) {
                        if (ownerMap[nIdx] != -1 && ownerMap[nIdx] != i) {
                            bestAttackIdx = nIdx;
                            bestDist = dist; 
                        }
                        else if (densityMap[nIdx] < MAX_DENSITY) {
                            bestMoveIdx = nIdx;
                            bestDist = dist;
                        }
                    }
                }

                if (bestAttackIdx != -1) {
                    Particle enemy = particleMap[bestAttackIdx];
                    if (enemy != null) {
                        enemy.takeDamage(VOL_ENERGIE);
                        part.heal(VOL_ENERGIE);
                    }
                }
                else if (bestMoveIdx != -1) {
                    int oldIdx = y * width + x;
                    densityMap[oldIdx]--;
                    densityMap[bestMoveIdx]++;
                    
                    ownerMap[oldIdx] = -1;
                    ownerMap[bestMoveIdx] = i;
                    
                    part.setX(bestMoveIdx % width);
                    part.setY(bestMoveIdx / width);
                }
            }
        }
    }
    
    private void handleConversions() {
        List<Particle> toConvertRedToGreen = new ArrayList<>();
        List<Particle> toConvertGreenToRed = new ArrayList<>();
        
        Iterator<Particle> itRed = players[0].getParticles().iterator();
        while (itRed.hasNext()) {
            Particle p = itRed.next();
            if (p.getLife() <= SEUIL_CONVERSION) {
                itRed.remove();
                p.convertTo(1);
                toConvertRedToGreen.add(p);
            } else {
                p.heal(1);
            }
        }
        
        Iterator<Particle> itGreen = players[1].getParticles().iterator();
        while (itGreen.hasNext()) {
            Particle p = itGreen.next();
            if (p.getLife() <= SEUIL_CONVERSION) {
                itGreen.remove();
                p.convertTo(0);
                toConvertGreenToRed.add(p);
            } else {
                p.heal(1);
            }
        }
        
        players[1].getParticles().addAll(toConvertRedToGreen);
        players[0].getParticles().addAll(toConvertGreenToRed);
    }
    
    public void update() {
        gradientCalcul();
        moveAndAttack();
        handleConversions();
    }
    
    public void setCursor(int x, int y) { setCursor(0, x, y); }
    public void setCursor(int playerId, int x, int y) { 
        if (playerId < 0 || playerId >= players.length) return;
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        if (isObstacle(safeX, safeY)) return;
        players[playerId].setCursor(safeX, safeY); 
    }
    private void addBorders() {
        for (int x = 0; x < width; x++) { setObstacle(x, 0, true); setObstacle(x, height - 1, true); }
        for (int y = 0; y < height; y++) { setObstacle(0, y, true); setObstacle(width - 1, y, true); }
    }
    private void clearAreaAroundCursor(Player p) { //pour le spawn du curseur
        int r = 10;
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) { setObstacle(x, y, false); }
        }
    }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getCursorX() { return players[0].getCursorX(); }
    public int getCursorY() { return players[0].getCursorY(); }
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
        if (x >= 0 && x < width && y >= 0 && y < height) { obstacles[y * width + x] = val; }
    }
}