package liquidwar;

import javafx.scene.paint.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Player {
    private final int id;
    private final int colorInt;
    private final Color color;
    
    private int cursorX;
    private int cursorY;
    
    private final List<Particle> particles;

    public Player(int id, Color color, int startX, int startY) {
        this.id = id;
        this.color = color;
        
        // Conversion de Color (JavaFX) vers int ARGB pour le rendu PixelWriter
        int r = (int) (color.getRed() * 255);
        int g = (int) (color.getGreen() * 255);
        int b = (int) (color.getBlue() * 255);
        int a = (int) (color.getOpacity() * 255);
        this.colorInt = (a << 24) | (r << 16) | (g << 8) | b;
        
        this.cursorX = startX;
        this.cursorY = startY;
        this.particles = new ArrayList<>();
    }

    /**
     * Génère des particules en évitant les obstacles et les doublons (occGlobal).
     */
    public void spawnSafeParticles(int count, int w, int h, boolean[] obstacles, boolean[] occGlobal) {
        Random rng = new Random();
        int spawned = 0;

        while (spawned < count) {
            int px = rng.nextInt(w);
            int py = rng.nextInt(h);
            int idx = py * w + px;

            // Vérification des limites et des obstacles
            if (idx < 0 || idx >= obstacles.length) continue;
            if (obstacles[idx]) continue;
            if (occGlobal[idx]) continue; // Évite les doublons de position au spawn

            occGlobal[idx] = true;
            particles.add(new Particle(px, py, this.id));
            spawned++;
        }
    }

    /**
     * Ajoute une particule à l'équipe (utilisé lors des conversions).
     */
    public void addParticle(Particle p) {
        particles.add(p);
    }

    public void setCursor(int x, int y) {
        this.cursorX = x;
        this.cursorY = y;
    }

    // --- Getters ---
    public int getId() { return id; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public int getColorInt() { return colorInt; }
    public Color getColor() { return color; } // Requis par GameView
    public List<Particle> getParticles() { return particles; }
}