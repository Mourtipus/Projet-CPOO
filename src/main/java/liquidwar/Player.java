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
    private BotStrategy strategy;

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
        
        // Rayon de déploiement (100 pixels autour du curseur)
        int radius = 100; 

        // Sécurité pour éviter une boucle infinie
        int attempts = 0;
        int maxAttempts = count * 200; 

        while (spawned < count && attempts < maxAttempts) {
            attempts++;
            
            // 1. Position relative au curseur (carré de taille radius*2)
            int dx = rng.nextInt(radius * 2 + 1) - radius;
            int dy = rng.nextInt(radius * 2 + 1) - radius;
            
            // On peut aussi faire un cercle pour faire plus joli (optionnel)
            if (dx*dx + dy*dy > radius*radius) continue;

            int px = this.cursorX + dx;
            int py = this.cursorY + dy;

            // 2. Vérifications de sécurité
            if (px < 0 || px >= w || py < 0 || py >= h) continue; // Hors map
            
            int idx = py * w + px;
            if (obstacles[idx]) continue; // Mur
            if (occGlobal[idx]) continue; // Déjà pris

            // 3. Validation
            occGlobal[idx] = true;
            particles.add(new Particle(px, py, this.id));
            spawned++;
        }
        
        System.out.println("Joueur " + id + " : " + spawned + " particules spawnées.");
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

    public void think(GameModel m) { 
        if (strategy != null) strategy.execute(this, m); 
    }
    public void setStrategy(BotStrategy s) { 
        this.strategy = s; 
    }
    
}