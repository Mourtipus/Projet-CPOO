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
        int spawned = 0, radius = 100, attempts = 0, maxAttempts = count * 100;
        while (spawned < count && attempts < maxAttempts) {
            attempts++;
            int dx = rng.nextInt(radius * 2 + 1) - radius;
            int dy = rng.nextInt(radius * 2 + 1) - radius;
            if (dx*dx + dy*dy > radius*radius) continue;

            int px = cursorX + dx, py = cursorY + dy;
            if (px < 0 || px >= w || py < 0 || py >= h) continue;
            int idx = py * w + px;
            if (obstacles[idx] || occ[idx]) continue;

            occ[idx] = true;
            particles.add(new Particle(px, py, id));
            spawned++;
        }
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