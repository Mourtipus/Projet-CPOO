package liquidwar;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// ZÉRO import JavaFX ici ! Le modèle reste pur.

public class Player {
    private final int id;
    
    // On stocke la couleur en format entier ARGB (Alpha-Red-Green-Blue)
    // C'est universel (Android, Web, Console...) et léger.
    private final int colorInt; 
    
    private int cursorX;
    private int cursorY;
    
    private final List<Particle> particles;

    // Constructeur modifié pour accepter un int (venant de GameModel)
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

            if (idx < 0 || idx >= obstacles.length) continue;
            if (obstacles[idx]) continue;
            if (occGlobal[idx]) continue; // ✅ évite doublons

            occGlobal[idx] = true;
            particles.add(new Particle(px, py, this.id));
            spawned++;
        }
    }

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
    
    // On ne renvoie QUE l'int. La Vue se débrouillera pour en faire une couleur.
    public int getColorInt() { return colorInt; }
    
    public List<Particle> getParticles() { return particles; }
}