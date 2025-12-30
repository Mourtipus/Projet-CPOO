package liquidwar;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

public class GameView {
    private final GameModel model;
    private final Canvas canvas;
    private final GraphicsContext gc;
    private final WritableImage bufferImage;
    private final PixelWriter pixelWriter;
    private final int[] rawPixels; 
    private boolean debugMode = false;

    public GameView(GameModel model) {
        this.model = model;
        this.canvas = new Canvas(model.getWidth(), model.getHeight());
        this.gc = canvas.getGraphicsContext2D();
        this.bufferImage = new WritableImage(model.getWidth(), model.getHeight());
        this.pixelWriter = bufferImage.getPixelWriter();
        this.rawPixels = new int[model.getWidth() * model.getHeight()];
    }

    public Canvas getCanvas() { return canvas; }

    public void toggleDebug() {
        this.debugMode = !this.debugMode;
    }

    public void render(double fps) {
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
            int baseColor = p.getColorInt(); 
            
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    // --- T-013 : APPLICATION DE LA LUMINOSITÉ ---
                    int finalColor = applyLighting(baseColor, part.getLife());
                    rawPixels[py * width + px] = finalColor;
                }
            }
        }

        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
        // 3. Dessiner les curseurs
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }
        
        if (debugMode) {
            drawDebugInfo(fps);
        }

        // --- T-012 : AFFICHAGE DU SCORE ---
        drawHUD();

        // --- T-014 : ÉCRAN DE VICTOIRE ---
        checkAndDrawVictory();
    }

    private void drawDebugInfo(double fps) {
        gc.setFill(Color.WHITE);
        gc.setFont(new Font("Monospaced", 14));
        
        long totalEnergy = model.calculerEnergieTotale();
        int totalParticles = 0;
        for(Player p : model.getAllPlayers()) totalParticles += p.getParticles().size();
        
        String info = String.format("""
            FPS: %.1f
            Particules: %d
            Énergie Totale: %d
            """, fps, totalParticles, totalEnergy);
            
        gc.fillText(info,100, 60);
    }

    private void drawHUD() {
        Player[] players = model.getAllPlayers();
        int c0 = players[0].getParticles().size();
        int c1 = players[1].getParticles().size();
        int total = c0 + c1;
        if (total == 0) return;

        double w = canvas.getWidth();
        double hudH = 30;
        double ratio = (double) c0 / total;

        // Barre de fond (Joueur 1)
        gc.setFill(players[1].getColor().darker());
        gc.fillRect(0, 0, w, hudH);

        // Barre de premier plan (Joueur 0)
        gc.setFill(players[0].getColor().darker());
        gc.fillRect(0, 0, w * ratio, hudH);

        // Texte
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.fillText("ROUGE: " + c0, 15, 20);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText("VERT: " + c1, w - 15, 20);
    }

    private void checkAndDrawVictory() {
        Player[] players = model.getAllPlayers();
        int c0 = players[0].getParticles().size();
        int c1 = players[1].getParticles().size();

        if (c0 == 0 || c1 == 0) {
            String winner = (c0 > 0) ? "ROUGE" : "VERT";
            Color winColor = (c0 > 0) ? players[0].getColor() : players[1].getColor();
            double w = canvas.getWidth();
            double h = canvas.getHeight();

            // Overlay
            gc.setFill(Color.rgb(0, 0, 0, 0.7));
            gc.fillRect(0, 0, w, h);

            // Message
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(winColor);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 40));
            gc.fillText("VICTOIRE " + winner + " !", w / 2, h / 2);
            
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", 16));
            gc.fillText("Toutes les particules adverses ont été converties.", w / 2, h / 2 + 40);
        }
    }

    private void drawCursor(Player p) {
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        gc.setStroke(p.getColor()); 
        gc.setLineWidth(2);
        gc.strokeLine(cx - 10, cy, cx + 10, cy);
        gc.strokeLine(cx, cy - 10, cx, cy + 10);
    }

    private int applyLighting(int color, int life) {
        if (life >= GameModel.ENERGIE_MAX) return color;
        double ratio = (double) life / GameModel.ENERGIE_MAX;
        double brightness = 0.2 + (0.8 * ratio);
        
        int a = (color >> 24) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        
        r = (int)(r * brightness);
        g = (int)(g * brightness);
        b = (int)(b * brightness);
        
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}