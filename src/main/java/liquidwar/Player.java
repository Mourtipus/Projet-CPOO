package liquidwar;

import javafx.scene.paint.Color;
import java.util.List;

/**
 * Snapshot immuable d'un joueur.
 */
public record Player(
    int id,
    Color color,
    int colorInt,
    int cursorX,
    int cursorY,
    List<Particle> particles
) {
    public Player withCursor(int x, int y) {
        return new Player(id, color, colorInt, x, y, particles);
    }

    public Player withParticles(List<Particle> nextParticles) {
        return new Player(id, color, colorInt, cursorX, cursorY, nextParticles);
    }

    // Méthodes de compatibilité
    public int getId() { return id; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public int getColorInt() { return colorInt; }
    public Color getColor() { return color; }
    public List<Particle> getParticles() { return particles; }
}