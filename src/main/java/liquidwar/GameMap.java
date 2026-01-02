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
    private final int seed;
    private final MapTheme theme;

    public GameMap(int width, int height, String mapName) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.seed = new Random().nextInt();
        
        // 1. Thème
        if (mapName != null) {
            if (mapName.contains("level1")) {
                this.theme = MapTheme.ALGERIA;
            } 
            else if (mapName.contains("eiffel")) {
                this.theme = MapTheme.PARIS; // La map "eiffel.txt" aura le fond Paris
            }
            else if (mapName.contains("invader") || mapName.contains("clock")) {
                this.theme = MapTheme.SPACE; // Invader et Clock auront le fond Espace
            }
            else {
                this.theme = MapTheme.STANDARD;
            }
        } else {
            this.theme = MapTheme.STANDARD;
        }

        // 2. Chargement
        if (mapName != null && mapName.endsWith(".txt")) {
            loadFromText(mapName);
        } else if (mapName != null && !mapName.equals("RANDOM")) {
            generateRandom(); 
        } else {
            generateRandom();
        }

        // 3. --- ETAPE CRUCIALE : NETTOYAGE DES ZONES ISOLÉES ---
        keepLargestZoneOnly(); 
    }

    /**
     * Algorithme de remplissage (Flood Fill).
     * Trouve la plus grande zone vide connectée et bouche tout le reste.
     */
    private void keepLargestZoneOnly() {
        boolean[] visited = new boolean[width * height];
        List<List<Integer>> regions = new ArrayList<>();

        // 1. Identifier toutes les régions déconnectées
        for (int i = 0; i < obstacles.length; i++) {
            if (!obstacles[i] && !visited[i]) {
                // On a trouvé une nouvelle zone vide non visitée -> on l'explore
                List<Integer> region = new ArrayList<>();
                exploreRegion(i, visited, region);
                regions.add(region);
            }
        }

        if (regions.isEmpty()) return; // Map pleine de murs ??

        // 2. Trouver la plus grande région
        List<Integer> biggestRegion = regions.get(0);
        for (List<Integer> region : regions) {
            if (region.size() > biggestRegion.size()) {
                biggestRegion = region;
            }
        }

        // 3. Reboucher toutes les autres régions (les transformer en murs)
        int closedCount = 0;
        for (List<Integer> region : regions) {
            if (region != biggestRegion) {
                for (int idx : region) {
                    obstacles[idx] = true; // Hop, c'est un mur maintenant
                    closedCount++;
                }
            }
        }
        
        if (closedCount > 0) {
            System.out.println("Nettoyage Map : " + closedCount + " pixels inaccessibles ont été bouchés.");
        }
    }

    // Parcours en largeur (BFS) itératif pour éviter StackOverflow
    private void exploreRegion(int startIdx, boolean[] visited, List<Integer> region) {
        List<Integer> queue = new ArrayList<>();
        queue.add(startIdx);
        visited[startIdx] = true;
        region.add(startIdx);

        int head = 0;
        int[] neighbors = {-1, 1, -width, width}; // Gauche, Droite, Haut, Bas

        while(head < queue.size()) {
            int currentIdx = queue.get(head++);
            int cx = currentIdx % width;
            int cy = currentIdx / width;

            for (int offset : neighbors) {
                int neighborIdx = currentIdx + offset;
                
                // Vérifications de limites
                if (neighborIdx < 0 || neighborIdx >= obstacles.length) continue;
                
                // Gestion des bords gauche/droite (pour éviter le wrap-around)
                int nx = neighborIdx % width;
                if (Math.abs(nx - cx) > 1) continue; 

                // Si c'est vide et pas encore visité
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
            String path = "/Maps/" + mapName; // Vérifie que le dossier est bien 'Maps' ou 'maps'
            InputStream is = getClass().getResourceAsStream(path);
            
            if (is == null) {
                System.err.println("ERREUR : Fichier texte introuvable '" + path + "'. Génération aléatoire.");
                generateRandom();
                return;
            }

            // Lecture du fichier ligne par ligne
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    lines.add(line);
                }
            }

            if (lines.isEmpty()) {
                generateRandom();
                return;
            }

            int textHeight = lines.size();
            int textWidth = lines.get(0).length();

            // Remplissage de la grille de jeu
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    // Règle de 3 pour trouver le caractère correspondant
                    // (On étire le petit fichier texte sur le grand écran)
                    int ty = (y * textHeight) / height;
                    int tx = (x * textWidth) / width;

                    // Sécurité anti-crash si le fichier est mal formaté
                    if (ty >= textHeight) ty = textHeight - 1;
                    String currentRow = lines.get(ty);
                    if (tx >= currentRow.length()) tx = currentRow.length() - 1;

                    char c = currentRow.charAt(tx);

                    // SI C'EST UN DIESE (#), C'EST UN MUR
                    if (c == '#') {
                        set(x, y, true);
                    } else {
                        set(x, y, false);
                    }
                }
            }
            
            System.out.println("Map ASCII chargée : " + mapName);

        } catch (Exception e) {
            e.printStackTrace();
            generateRandom();
        }
    }

    private void generateRandom() {
        Arrays.fill(obstacles, false);
        double scale = 0.02;
        double threshold = 0.1;
        
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double noiseValue = PerlinNoise.noise(x * scale, y * scale, seed);
                if (noiseValue > threshold) {
                    set(x, y, true);
                }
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

    // --- ACCESSEURS ---

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    public void set(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean[] getRawData() { return obstacles; }
    public MapTheme getTheme() {
        return this.theme;
    }
}