package liquidwar;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class GameMap {
    private final int width;
    private final int height;
    private final boolean[] obstacles;
    private final int seed; // La graine partagée en réseau
    private final MapTheme theme;

    // Constructeur fusionné
    public GameMap(int width, int height, String mapName, int seed) {
        this.width = width;
        this.height = height;
        this.seed = seed;
        this.obstacles = new boolean[width * height];
        
        // --- NOUVELLE GESTION DES COULEURS ---
        
        // 1. On crée un générateur aléatoire basé sur la graine de la partie
        // Cela garantit que tous les joueurs en réseau voient la même couleur !
        Random colorRng = new Random(seed);

        // 2. Couleur de fond : Toujours la même (Gris très foncé, presque noir)
        // 0xFF101010 est un gris anthracite élégant
        int fixedBackground = 0xFF101010; 

        // 3. Couleur des murs : Aléatoire mais "VIVE" (pour bien contraster)
        // On génère des composantes R, G, B assez hautes (> 100) pour éviter les murs sombres
        int r = 100 + colorRng.nextInt(155);
        int g = 100 + colorRng.nextInt(155);
        int b = 100 + colorRng.nextInt(155);
        
        // On construit la couleur ARGB (Alpha = 255 -> 0xFF)
        int randomWallColor = 0xFF000000 | (r << 16) | (g << 8) | b;

        // 4. On assigne le thème
        // Fond gauche et droite identiques = Fond uni
        this.theme = new MapTheme(randomWallColor, fixedBackground, fixedBackground);

        // --- CHARGEMENT DE LA MAP (Inchangé) ---
        
        if (mapName != null && mapName.endsWith(".txt")) {
            loadFromText(mapName);
        } else {
            generateRandom();
        }

        keepLargestZoneOnly(); 
    }

    // --- Tes méthodes existantes ---
    private void keepLargestZoneOnly() {
        boolean[] visited = new boolean[width * height];
        List<List<Integer>> regions = new ArrayList<>();
        for (int i = 0; i < obstacles.length; i++) {
            if (!obstacles[i] && !visited[i]) {
                List<Integer> region = new ArrayList<>();
                exploreRegion(i, visited, region);
                regions.add(region);
            }
        }
        if (regions.isEmpty()) return;
        List<Integer> biggestRegion = regions.get(0);
        for (List<Integer> region : regions) if (region.size() > biggestRegion.size()) biggestRegion = region;
        for (List<Integer> region : regions) {
            if (region != biggestRegion) for (int idx : region) obstacles[idx] = true;
        }
    }

    private void exploreRegion(int startIdx, boolean[] visited, List<Integer> region) {
        List<Integer> queue = new ArrayList<>();
        queue.add(startIdx);
        visited[startIdx] = true;
        region.add(startIdx);
        int head = 0;
        int[] neighbors = {-1, 1, -width, width};
        while(head < queue.size()) {
            int currentIdx = queue.get(head++);
            for (int offset : neighbors) {
                int neighborIdx = currentIdx + offset;
                if (neighborIdx < 0 || neighborIdx >= obstacles.length) continue;
                if (Math.abs((neighborIdx % width) - (currentIdx % width)) > 1) continue; 
                if (!obstacles[neighborIdx] && !visited[neighborIdx]) {
                    visited[neighborIdx] = true;
                    region.add(neighborIdx);
                    queue.add(neighborIdx);
                }
            }
        }
    }

    private void loadFromText(String mapName) {
        try {
            String path = "/Maps/" + mapName;
            InputStream is = getClass().getResourceAsStream(path);
            if (is == null) { generateRandom(); return; }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) if (!line.trim().isEmpty()) lines.add(line);
            if (lines.isEmpty()) { generateRandom(); return; }
            int textHeight = lines.size();
            int textWidth = lines.get(0).length();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int ty = (y * textHeight) / height;
                    int tx = (x * textWidth) / width;
                    if (ty >= textHeight) ty = textHeight - 1;
                    String s = lines.get(ty);
                    if (tx >= s.length()) tx = s.length() - 1;
                    if (s.charAt(tx) == '#') set(x, y, true);
                    else set(x, y, false);
                }
            }
        } catch (Exception e) { e.printStackTrace(); generateRandom(); }
    }

    private void generateRandom() {
        Arrays.fill(obstacles, false);
        double scale = 0.02;
        double threshold = 0.1;
        // PARTIE AMI : On utilise la seed pour le bruit
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (PerlinNoise.noise(x * scale, y * scale, seed) > threshold) set(x, y, true);
            }
        }
        for (int i = 0; i < 4; i++) lisser();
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

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    public void set(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) obstacles[y * width + x] = val;
    }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean[] getRawData() { return obstacles; }
    public MapTheme getTheme() { return this.theme; }
}