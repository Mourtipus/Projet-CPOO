package liquidwar;

import javafx.scene.paint.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Player {
    private final int id;
    private final Color color;
    private final int colorInt;
    
    private int cursorX;
    private int cursorY;
    
    private final List<Particle> particles;

    public Player(int id, Color color, int startX, int startY) {
        this.id = id;
        this.color = color;
        this.cursorX = startX;
        this.cursorY = startY;
        
        int r = (int) (color.getRed() * 255);
        int g = (int) (color.getGreen() * 255);
        int b = (int) (color.getBlue() * 255);
        this.colorInt = (255 << 24) | (r << 16) | (g << 8) | b;

        this.particles = new ArrayList<>();
    }

    public void spawnSafeParticles(int count, int w, int h, boolean[] obstacles) {
        Random rng = new Random();
        int spawned = 0;
        while (spawned < count) {
            int px = rng.nextInt(w);
            int py = rng.nextInt(h);
            int idx = py * w + px;

            if (!obstacles[idx]) {
                // CORRECTION : On passe l'ID du joueur au constructeur
                particles.add(new Particle(px, py, this.id));
                spawned++;
            }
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
    public Color getColor() { return color; }
    public int getColorInt() { return colorInt; }
    public List<Particle> getParticles() { return particles; }
}