package liquidwar;

import java.util.Arrays;
import java.util.Random;
import javafx.scene.paint.Color;

public class GameModel {
    private final int width;
    private final int height;
    private final boolean[] obstacles;
    private final int[] distances; 
    private final int seed;
    private final Player player;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.distances = new int[width * height];
        this.seed = new Random().nextInt();
        this.player = new Player(1, Color.RED, width/2, height/2, width, height);

        generateMap();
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
        clearAreaAroundCursor();
    }
    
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

    private void clearAreaAroundCursor() { //pour le spawn du curseur, qu'on ait pas de mur à l'endroit où on spawn (à cause du random)
        int r = 10;
        int cx = player.getCursorX();
        int cy = player.getCursorY();
        
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) {
                setObstacle(x, y, false);
            }
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    
    public int getCursorX() { return player.getCursorX(); }
    public int getCursorY() { return player.getCursorY(); }
    
    public void setCursor(int x, int y) { 
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        player.setCursor(safeX, safeY); 
    }

    public Player getPlayer() { return player; }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    public int getDistance(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return Integer.MAX_VALUE;
        return distances[y * width + x];
    }

    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }

    private void gradientCalcul(){
        Arrays.fill(distances, Integer.MAX_VALUE); 
        int cursorIdx = player.getCursorY() * width + player.getCursorX();  
        if (obstacles[cursorIdx]) return;
        distances[cursorIdx] = 0; 
        int[] queue = new int[width * height];
        int tail = 0;
        int tete = 0;
        queue[tail++] = cursorIdx;
        
        //haut,bas,gauche,droite
        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};

        while(tete != tail){
            int current = queue[tete++];
            int cDistances = distances[current];

            int cx = current % width;
            int cy = current / width;

            for (int i = 0; i < 4; i++) { 
                int nx = cx + dx[i];
                int ny = cy + dy[i];

                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    int neighborIdx = ny * width + nx;

                    //on a trouvé un chemin qui n'est pas un mur et qui est plus court, on se déplace donc on met à jour 
                    if (!obstacles[neighborIdx] && distances[neighborIdx] > cDistances + 1) {
                        distances[neighborIdx] = cDistances + 1;
                        queue[tail++] = neighborIdx;
                    }
                }
            }
        }
    }
    
    private void moveParticles() {
        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};
        for (Particle p : player.getParticles()) {
            int x = p.getX();
            int y = p.getY();
            int currentDist = getDistance(x, y);
            if (currentDist == 0 || currentDist == Integer.MAX_VALUE) continue; //on est au curseur ou elles sont bloqués
            int bestX = x;
            int bestY = y;
            int bestDist = currentDist;
            for (int i = 0; i < 4; i++) { //parcours des 4 directions
                int nx = x + dx[i];
                int ny = y + dy[i];
                int dist = getDistance(nx, ny);   
                if (dist < bestDist) {//une meilleure distance a été trouvée
                    bestDist = dist;
                    bestX = nx;
                    bestY = ny;
                }
            }
            if (bestDist < currentDist) {//une meilleure distance a été trouvée on déplace la particule
                p.setX(bestX);
                p.setY(bestY);
            }
        }
    }
    
    public void update() {
        gradientCalcul();
        moveParticles();
    }
}