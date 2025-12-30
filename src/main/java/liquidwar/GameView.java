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
    
    // Pour mesurer le temps de rendu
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
        // T-019 : Début chrono Rendu
        long startRender = System.nanoTime();

        int width = model.getWidth();
        int height = model.getHeight();
        int colorWall = 0xFFFF8000; 
        int colorBlack = 0xFF000000;

        for (int i = 0; i < rawPixels.length; i++) {
            if (model.isObstacle(i % width, i / width)) {
                rawPixels[i] = colorWall;
            } else {
                rawPixels[i] = colorBlack;
            }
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
        
        // T-019 : Fin chrono Rendu
        long endRender = System.nanoTime();
        this.lastRenderTimeMs = (endRender - startRender) / 1_000_000.0;

        if (debugMode) {
            drawDebugInfo(fps);
        }

        drawHUD();
        checkAndDrawVictory();
    }

    private void drawDebugInfo(double fps) {
        gc.setFill(Color.WHITE);
        gc.setFont(new Font("Monospaced", 14));
        gc.setTextAlign(TextAlignment.LEFT);
        
        // Utilisation des nouvelles méthodes Streams du Modèle (T-019)
        long totalEnergy = model.calculerEnergieTotale();
        int totalParticles = model.compterParticules();
        
        String info = String.format("""
            FPS: %.1f
            Particules: %d | Énergie: %d
            --- BENCHMARK (ms) ---
            Gradient (Threads): %.2f
            Intentions (IA):    %.2f
            Mouvement/Combat:   %.2f
            Total Logique:      %.2f
            Total Rendu:        %.2f
            """, 
            fps, totalParticles, totalEnergy,
            model.getMsGradient(),
            model.getMsIntentions(),
            model.getMsDeplacements(),
            model.getMsTotal(),
            this.lastRenderTimeMs
        );
            
        // Affichage en bas à gauche pour ne pas gêner le HUD
        gc.fillText(info, 10, 60);
    }

    private void drawHUD() {
        Player[] players = model.getAllPlayers();
        // size() est O(1), pas besoin de stream ici pour l'affichage temps réel rapide
        int c0 = players[0].getParticles().size();
        int c1 = players[1].getParticles().size();
        int total = c0 + c1;
        if (total == 0) return;

        double w = canvas.getWidth();
        double hudH = 30;
        double ratio = (double) c0 / total;

        gc.setFill(intToColor(players[1].getColorInt()).darker());
        gc.fillRect(0, 0, w, hudH);

        gc.setFill(intToColor(players[0].getColorInt()).darker());
        gc.fillRect(0, 0, w * ratio, hudH);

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
            int winColorInt = (c0 > 0) ? players[0].getColorInt() : players[1].getColorInt();
            
            double w = canvas.getWidth();
            double h = canvas.getHeight();

            gc.setFill(Color.rgb(0, 0, 0, 0.7));
            gc.fillRect(0, 0, w, h);

            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(intToColor(winColorInt));
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 40));
            gc.fillText("VICTOIRE " + winner + " !", w / 2, h / 2);
            
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", 16));
            gc.fillText("Partie Terminée.", w / 2, h / 2 + 40);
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

    private Color intToColor(int argb) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Color.rgb(r, g, b, a / 255.0);
    }
}