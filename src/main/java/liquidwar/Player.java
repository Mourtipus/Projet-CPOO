package liquidwar;

import javafx.scene.paint.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Player {
    private final int id;
    
    private final int colorInt;
    
    private int cursorX;
    private int cursorY;
    
    private final List<Particle> particles;

    public Player(int id, int colorHex, int startX, int startY) {
        this.id = id;
        this.colorInt = colorHex; // Exemple : 0xFFFF0000 pour rouge
        this.cursorX = startX;
        this.cursorY = startY;
        this.particles = new ArrayList<>();
    }

    public void spawnSafeParticles(int count, int w, int h, boolean[] obstacles, boolean[] occGlobal) {
    Random rng = new Random();
    int spawned = 0;

    while (spawned < count) {
        int px = rng.nextInt(w);
        int py = rng.nextInt(h);
        int idx = py * w + px;

        if (obstacles[idx]) continue;
        if (occGlobal[idx]) continue; // ✅ évite doublons

        occGlobal[idx] = true;
        particles.add(new Particle(px, py, this.id));
        spawned++;
        
    }
}

    
    // Pour ajouter une particule qu'on vient de voler à l'ennemi
    public void addParticle(Particle p) {
        particles.add(p);
    }

    public void setCursor(int x, int y) {
        this.cursorX = x;
        this.cursorY = y;
    }

    public int getId() { return id; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public int getColorInt() { return colorInt; }
    public List<Particle> getParticles() { return particles; }
}