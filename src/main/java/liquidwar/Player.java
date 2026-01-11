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

    // utilise le générateur aléatoire partagé pour que le spawn soit identique sur tous les clients. 
   
    public void spawnSafeParticlesDeterminist(int count, int w, int h, boolean[] obstacles, boolean[] occ, Random rng) {
        int spawned = 0;
        int radius = 100;
        
        int attempts = 0;
        int maxRandomAttempts = count * 20; 

        while (spawned < count && attempts < maxRandomAttempts) {
            attempts++;
            int dx = rng.nextInt(radius * 2 + 1) - radius;
            int dy = rng.nextInt(radius * 2 + 1) - radius;
            
            // On reste dans le cercle
            if (dx * dx + dy * dy > radius * radius) continue;

            int px = cursorX + dx;
            int py = cursorY + dy;


            if (isValidSpawn(px, py, w, h, obstacles, occ)) {
                occ[py * w + px] = true;
                particles.add(new Particle(px, py, id));
                spawned++;
            }
        }

        // si toute les particules on pas spawn dans le rayon voulu
        if (spawned < count) {
            
            // on cherche n'importe quelle case libre sur la carte, 
            // pour pas que ca aille trop loin non plus on recherche depuis la position du curseur
            int startIdx = cursorY * w + cursorX;
            
            for (int i = 0; i < w * h && spawned < count; i++) {
                int idx = (startIdx + i) % (w * h);
                
                //pas mur et pas occupé par une autre particule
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

    private boolean isValidSpawn(int x, int y, int w, int h, boolean[] obstacles, boolean[] occ) {
        if (x < 0 || x >= w || y < 0 || y >= h) return false; // hors map
        int idx = y * w + x;
        return !obstacles[idx] && !occ[idx]; // pas un mur et pas occupé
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