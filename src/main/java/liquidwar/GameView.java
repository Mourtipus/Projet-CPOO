package liquidwar;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

public class GameView {
    private final GameModel model;
    private final Canvas canvas;
    private final GraphicsContext gc;
    private final WritableImage bufferImage;
    private final PixelWriter pixelWriter;
    private final int[] rawPixels; 

    public GameView(GameModel model) {
        this.model = model;
        this.canvas = new Canvas(model.getWidth(), model.getHeight());
        this.gc = canvas.getGraphicsContext2D();
        this.bufferImage = new WritableImage(model.getWidth(), model.getHeight());
        this.pixelWriter = bufferImage.getPixelWriter();
        this.rawPixels = new int[model.getWidth() * model.getHeight()];
    }

    public Canvas getCanvas() { return canvas; }

    public void render() {
        int width = model.getWidth();
        int height = model.getHeight();
        int colorWall = 0xFFFF8000; // Orange pour les murs
        int colorBlack = 0xFF000000;

        // 1. Fond (Murs vs Vide)
        for (int i = 0; i < rawPixels.length; i++) {
            if (model.isObstacle(i % width, i / width)) {
                rawPixels[i] = colorWall;
            } else {
                rawPixels[i] = colorBlack;
            }
        }

        // 2. Particules de TOUS les joueurs
        for (Player p : model.getAllPlayers()) {
            int baseColor = p.getColorInt(); // Couleur officielle du joueur
            
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                
                // Vérif limites (sécurité rendering)
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    
                    // --- T-013 : APPLICATION DE LA LUMINOSITÉ ---
                    int finalColor = applyLighting(baseColor, part.getLife());
                    
                    rawPixels[py * width + px] = finalColor;
                }
            }
        }

        // Envoi des pixels à l'écran
        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
        // 3. Dessiner les curseurs
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }
    }

    private void drawCursor(Player p) {
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        gc.setStroke(intToColor(p.getColorInt())); 
        gc.setLineWidth(2);
        gc.strokeLine(cx - 10, cy, cx + 10, cy);
        gc.strokeLine(cx, cy - 10, cx, cy + 10);
    }

    private Color intToColor(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Color.rgb(r, g, b);
    }
    
    // --- T-013 : ALGORITHME DE LUMINOSITÉ ---
    // Dans GameView.java

    // Dans GameView.java

    private int applyLighting(int color, int life) {
        // Optimisation : Si vie max, on ne calcule rien (couleur pure)
        if (life >= GameModel.ENERGIE_MAX) return color;
        
        // Calcul du ratio (0.0 à 1.0)
        double ratio = (double) life / GameModel.ENERGIE_MAX;
        
        // FORMULE ACCENTUÉE :
        // On va de 0.2 (très sombre) à 1.0 (normal)
        // Cela crée un contraste beaucoup plus fort qu'avant
        double brightness = 0.2 + (0.8 * ratio);
        
        // Extraction des couleurs
        int a = (color >> 24) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        
        // Application
        r = (int)(r * brightness);
        g = (int)(g * brightness);
        b = (int)(b * brightness);
        
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}