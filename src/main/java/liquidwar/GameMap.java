package liquidwar;

import java.util.Arrays;
import java.util.Random;

public class GameMap {
    private final int width;
    private final int height;
    private final boolean[] obstacles;
    private final int seed;

    public GameMap(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.seed = new Random().nextInt();
        
        generate(); // La map se construit toute seule à la création
    }

    private void generate() {
        Arrays.fill(obstacles, false);
        double scale = 0.02;
        double threshold = 0.1;
        
        // 1. Perlin Noise
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double noiseValue = PerlinNoise.noise(x * scale, y * scale, seed);
                if (noiseValue > threshold) {
                    set(x, y, true);
                }
            }
        }
        
        // 2. Lissage (Cellular Automata)
        for (int i = 0; i < 4; i++) lisser();
        
        // 3. Bordures
        addBorders();
    }

    private void lisser() {
        boolean[] nouveau = new boolean[width * height];
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int idx = y * width + x;
                int mursAutour = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        if (obstacles[(y + dy) * width + (x + dx)]) mursAutour++;
                    }
                }
                if (obstacles[idx]) nouveau[idx] = (mursAutour >= 4);
                else nouveau[idx] = (mursAutour >= 5);
            }
        }
        System.arraycopy(nouveau, 0, obstacles, 0, obstacles.length);
    }

    private void addBorders() {
        for (int x = 0; x < width; x++) { set(x, 0, true); set(x, height - 1, true); }
        for (int y = 0; y < height; y++) { set(0, y, true); set(width - 1, y, true); }
    }

    // --- ACCESSEURS ---

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    // Pour l'accès rapide via index (optimisation perf)
    public boolean isObstacleUnsafe(int idx) {
        return obstacles[idx];
    }

    public void set(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean[] getRawData() { return obstacles; } // Pour le gradient qui a besoin du tableau
}