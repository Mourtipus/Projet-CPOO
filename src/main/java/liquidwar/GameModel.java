package liquidwar;

import java.util.Arrays;
import java.util.Random;

public class GameModel {
    private final int width;
    private final int height;
    
    // Tableau 1D pour les obstacles (true = mur, false = vide)
    private final boolean[] obstacles;
    
    private int cursorX;
    private int cursorY;

    // Graine aléatoire pour que chaque partie soit différente mais cohérente
    private final int seed;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.cursorX = width / 2;
        this.cursorY = height / 2;
        this.seed = new Random().nextInt();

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
        clearAreaAroundCursor();//pour pas start le curseur près d'un mur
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

    private void clearAreaAroundCursor() {
        int r = 10;
        for(int y = cursorY - r; y <= cursorY + r; y++) {
            for(int x = cursorX - r; x <= cursorX + r; x++) {
                setObstacle(x, y, false);
            }
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }

    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }

    public void setCursor(int x, int y) {
        this.cursorX = Math.max(0, Math.min(x, width - 1));
        this.cursorY = Math.max(0, Math.min(y, height - 1));
    }
    
    public void update() {
        // Logique future ici
    }
}