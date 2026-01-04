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
    
    private double lastRenderTimeMs = 0;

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
        long startRender = System.nanoTime();

        int width = model.getWidth();
        int height = model.getHeight();
        int colorWall = 0xFFFF8000; 
        int colorBlack = 0xFF000000;

       
        for (int i = 0; i < rawPixels.length; i++) {
            rawPixels[i] = model.isObstacle(i % width, i / width) ? colorWall : colorBlack;
        }

  
        for (Player p : model.getAllPlayers()) {
            int baseColor = p.getColorInt(); 
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    int finalColor = applyLighting(baseColor, part.getLife());
                    rawPixels[py * width + px] = finalColor;
                }
            }
        }

       
        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
       
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }
        
        drawHUD();
        checkAndDrawVictory();

        long endRender = System.nanoTime();
        this.lastRenderTimeMs = (endRender - startRender) / 1_000_000.0;

        if (debugMode) {
            drawDebugInfo(fps);
        }
    }

  
    private void drawHUD() {
        Player[] players = model.getAllPlayers();
        int totalParticles = model.compterParticules();
        if (totalParticles == 0) return;

        double canvasWidth = canvas.getWidth();
        double hudHeight = 30;
        double currentX = 0;

        // On dessine un segment par joueur
        for (Player p : players) {
            int count = p.getParticles().size();
            if (count == 0) continue;

            double segmentWidth = (double) count / totalParticles * canvasWidth;
            
            // Couleur sombre du joueur pour la barre
            gc.setFill(intToColor(p.getColorInt()).darker().darker());
            gc.fillRect(currentX, 0, segmentWidth, hudHeight);
            
            // Affichage du texte par dessus le segment (si assez large)
            if (segmentWidth > 60) {
                gc.setFill(Color.WHITE);
                gc.setFont(Font.font("Arial", FontWeight.BOLD, 12));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("P" + (p.getId() + 1) + ": " + count, currentX + segmentWidth / 2, 20);
            }

            currentX += segmentWidth;
        }
    }

  
    private void checkAndDrawVictory() {
        if (!model.isGameOver()) return;

        int winnerId = model.getWinnerId();
        if (winnerId == -1) return;

        Player winner = model.getPlayer(winnerId);
        double w = canvas.getWidth();
        double h = canvas.getHeight();

        // Overlay de fin de partie
        gc.setFill(Color.rgb(0, 0, 0, 0.7));
        gc.fillRect(0, 0, w, h);

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(intToColor(winner.getColorInt()));
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 50));
        
        String name = "JOUEUR " + (winnerId + 1);
        gc.fillText("VICTOIRE " + name + " !", w / 2, h / 2);
        
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", 16));
        gc.fillText("Appuyez sur ECHAP pour revenir au menu.", w / 2, h / 2 + 50);
    }

    private void drawCursor(Player p) {
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        gc.setStroke(intToColor(p.getColorInt())); 
        gc.setLineWidth(2);
        
        // Forme du viseur (Croix + Petit cercle)
        gc.strokeLine(cx - 10, cy, cx + 10, cy);
        gc.strokeLine(cx, cy - 10, cx, cy + 10);
        gc.strokeOval(cx - 5, cy - 5, 10, 10);
    }

    private void drawDebugInfo(double fps) {
        gc.setFill(Color.WHITE);
        gc.setFont(new Font("Monospaced", 14));
        gc.setTextAlign(TextAlignment.LEFT);
        
        long totalEnergy = model.calculerEnergieTotale();
        int totalParticles = model.compterParticules();
        
        String info = String.format("""
            FPS: %.1f
            Particules: %d
            Énergie Totale: %d
            Render: %.2f ms
            """, 
            fps, totalParticles, totalEnergy, this.lastRenderTimeMs
        );
        gc.fillText(info, 10, 60);
    }

    private int applyLighting(int color, int life) {
        if (life >= GameModel.ENERGIE_MAX) return color;
        double ratio = (double) life / GameModel.ENERGIE_MAX;
        double brightness = 0.3 + (0.7 * ratio);
        
        int a = (color >> 24) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        
        r = (int)(r * brightness);
        g = (int)(g * brightness);
        b = (int)(b * brightness);
        
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private Color intToColor(int argb) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Color.rgb(r, g, b, a / 255.0);
    }
}