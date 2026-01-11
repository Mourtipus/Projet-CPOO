package liquidwar;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Player {
    private final int id;
    private final int colorInt; 
    private int cursorX, cursorY;
    private final List<Particle> particles = new ArrayList<>();
    private BotStrategy strategy;

    public Player(int id, int colorHex, int startX, int startY) {
        this.id = id;
        this.colorInt = colorHex;
        this.cursorX = startX;
        this.cursorY = startY;
    }

    /**
     * Utilise le générateur aléatoire partagé (Seed) pour que le spawn
     * soit identique sur tous les clients.
     */
    public void spawnSafeParticlesDeterminist(int count, int w, int h, boolean[] obstacles, boolean[] occ, Random rng) {
        int spawned = 0;
        int radius = 100;
        
        // 1. Essai Aléatoire (Rapide et joli)
        int attempts = 0;
        int maxRandomAttempts = count * 20; // On essaie un peu, mais pas trop longtemps

        while (spawned < count && attempts < maxRandomAttempts) {
            attempts++;
            int dx = rng.nextInt(radius * 2 + 1) - radius;
            int dy = rng.nextInt(radius * 2 + 1) - radius;
            
            // On reste dans le cercle
            if (dx * dx + dy * dy > radius * radius) continue;

            int px = cursorX + dx;
            int py = cursorY + dy;

            // Vérification limites + murs + déjà occupé
            if (isValidSpawn(px, py, w, h, obstacles, occ)) {
                occ[py * w + px] = true;
                particles.add(new Particle(px, py, id));
                spawned++;
            }
        }

        // 2. Si on n'a pas fini, on force le spawn (Mode "Secours")
        // On parcourt la carte en spirale ou on cherche juste des cases libres
        if (spawned < count) {
            System.out.println("Warning: Spawn forcé pour le joueur " + id + " (" + (count - spawned) + " restantes)");
            
            // On cherche n'importe quelle case libre sur la carte (en partant du curseur c'est mieux mais plus cher, 
            // ici on fait simple pour garantir le spawn : on parcourt toute la map)
            
            // Astuce : On commence la recherche à la position du curseur pour que ce soit pas trop loin
            int startIdx = cursorY * w + cursorX;
            
            for (int i = 0; i < w * h && spawned < count; i++) {
                // On tourne autour de l'index de départ (modulo taille map)
                int idx = (startIdx + i) % (w * h);
                
                // Si c'est libre (pas mur et pas occupé par une autre particule)
                if (!obstacles[idx] && !occ[idx]) {
                    int px = idx % w;
                    int py = idx / w;
                    
                    occ[idx] = true;
                    particles.add(new Particle(px, py, id));
                    spawned++;
                }
            }
        }
    }

    // Petite méthode utilitaire pour lisibilité
    private boolean isValidSpawn(int x, int y, int w, int h, boolean[] obstacles, boolean[] occ) {
        if (x < 0 || x >= w || y < 0 || y >= h) return false; // Hors map
        int idx = y * w + x;
        return !obstacles[idx] && !occ[idx]; // Pas un mur et pas occupé
    }
    public void addParticle(Particle p) { particles.add(p); }
    public void setCursor(int x, int y) { this.cursorX = x; this.cursorY = y; }
    public void think(GameModel m) { if (strategy != null) strategy.execute(this, m); }
    public void setStrategy(BotStrategy s) { this.strategy = s; }
    public int getId() { return id; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public int getColorInt() { return colorInt; }
    public List<Particle> getParticles() { return particles; }
}