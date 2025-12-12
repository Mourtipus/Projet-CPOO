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

     public Player(int id, Color color, int startX, int startY, int mapWidth, int mapHeight) {
        this.id = id;
        this.color = color;
        this.cursorX = startX;
        this.cursorY = startY;
        int r = (int) (color.getRed() * 255);
        int g = (int) (color.getGreen() * 255);
        int b = (int) (color.getBlue() * 255);
        this.colorInt = (255 << 24) | (r << 16) | (g << 8) | b;

        this.particles = new ArrayList<>();
        spawnParticles(4000, mapWidth, mapHeight);
    }

    private void spawnParticles(int count, int w, int h) {
        Random rng = new Random();
        for (int i = 0; i < count; i++) {
            int px = rng.nextInt(w);
            int py = rng.nextInt(h);
            particles.add(new Particle(px, py));
        }
    }


    

    public void setCursor(int x, int y) {
        this.cursorX = x;
        this.cursorY = y;
    }

    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public Color getColor() { return color; }
    public int getColorInt() { return colorInt; }
    public List<Particle> getParticles() { return particles; }
}