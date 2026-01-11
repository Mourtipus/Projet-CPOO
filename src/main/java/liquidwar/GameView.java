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
    
    // Optimisation : Cache du fond (Murs + Couleurs)
    private final int[] cachedBackground;

    private boolean debugMode = false;
    private double lastRenderTimeMs = 0;

    public GameView(GameModel model) {
        this.model = model;
        this.canvas = new Canvas(model.getWidth(), model.getHeight());
        this.gc = canvas.getGraphicsContext2D();
        this.bufferImage = new WritableImage(model.getWidth(), model.getHeight());
        this.pixelWriter = bufferImage.getPixelWriter();
        
        int size = model.getWidth() * model.getHeight();
        this.rawPixels = new int[size];
        this.cachedBackground = new int[size];
        
        // On calcule le fond une fois pour toutes au démarrage
        precomputeBackground();
    }

    private void precomputeBackground() {
        int width = model.getWidth();
        // On récupère le thème (qui ne contient plus d'image, juste des couleurs)
        MapTheme theme = model.getMap().getTheme();
        
        int wallColor = theme.wallColor();
        int bgLeft = theme.backgroundLeft();
        int bgRight = theme.backgroundRight();

        for (int i = 0; i < cachedBackground.length; i++) {
            int x = i % width;
            int y = i / width;

            // 1. MUR
            if (model.isObstacle(x, y)) {
                cachedBackground[i] = wallColor;
            } 
            // 2. FOND (Bicolore Gauche/Droite)
            else {
                if (x < width / 2) {
                    cachedBackground[i] = bgLeft;
                } else {
                    cachedBackground[i] = bgRight;
                }
            }
        }
        System.out.println("Background couleurs pré-calculé.");
    }

    public Canvas getCanvas() { return canvas; }

    public void toggleDebug() {
        this.debugMode = !this.debugMode;
    }

    public void render(double fps) {
        long startRender = System.nanoTime();

        int width = model.getWidth();
        int height = model.getHeight();

        // 1. COPIE RAPIDE DU FOND DEPUIS LE CACHE
        System.arraycopy(cachedBackground, 0, rawPixels, 0, cachedBackground.length);

        // 2. RENDU DES PARTICULES PAR DESSUS
        for (Player p : model.getAllPlayers()) {
            int baseColor = p.getColorInt(); 
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    int idx = py * width + px;
                    rawPixels[idx] = applyLighting(baseColor, part.getLife());
                }
            }
        }

        // 3. AFFICHAGE A L'ECRAN
        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
        // 4. CURSEURS
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }
        
        long endRender = System.nanoTime();
        this.lastRenderTimeMs = (endRender - startRender) / 1_000_000.0;

        // 5. DEBUG & UI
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
        
        long totalEnergy = model.calculerEnergieTotale();
        int totalParticles = model.compterParticules();
        
        String info = String.format("""
            FPS: %.1f
            Particules: %d | Énergie: %d
            Render Time: %.2f ms
            """, 
            fps, totalParticles, totalEnergy, this.lastRenderTimeMs
        );
            
        gc.fillText(info, 10, 60);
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
        }
    }

    private void drawCursor(Player p) {
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        gc.setStroke(Color.BLACK); 
        gc.setLineWidth(3);
        gc.strokeOval(cx - 10, cy - 10, 20, 20);
        
        gc.setStroke(intToColor(p.getColorInt()));
        gc.setLineWidth(2);
        gc.strokeOval(cx - 10, cy - 10, 20, 20);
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