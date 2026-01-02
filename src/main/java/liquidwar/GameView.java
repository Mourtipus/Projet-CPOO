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
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import java.io.InputStream;

public class GameView {
    private final GameModel model;
    private final Canvas canvas;
    private final GraphicsContext gc;
    private final WritableImage bufferImage;
    private final PixelWriter pixelWriter;
    
    // Le tableau qui sera envoyé à l'écran
    private final int[] rawPixels; 
    
    // OPTIMISATION : On stocke le fond + murs ici pour ne pas les recalculer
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
        
        // On pré-calcule le fond UNE SEULE FOIS au démarrage
        precomputeBackground();
    }

    /**
     * Cette méthode fait le travail lourd une seule fois au début.
     * Elle mélange l'image de fond et les murs dans un tableau statique.
     */
    private void precomputeBackground() {
        int width = model.getWidth();
        int height = model.getHeight();
        MapTheme theme = model.getMap().getTheme();
        
        // 1. Charger l'image si elle existe
        Image bgImage = null;
        PixelReader bgReader = null;
        double bgW = 0, bgH = 0;

        if (theme.backgroundImage() != null) {
            try {
                InputStream is = getClass().getResourceAsStream(theme.backgroundImage());
                if (is != null) {
                    bgImage = new Image(is);
                    bgReader = bgImage.getPixelReader();
                    bgW = bgImage.getWidth();
                    bgH = bgImage.getHeight();
                }
            } catch (Exception e) {
                System.err.println("Erreur image fond: " + e.getMessage());
            }
        }

        int wallColor = theme.wallColor();
        int fallbackColor = theme.fallbackColor();

        // 2. Remplir le cache pixel par pixel
        for (int i = 0; i < cachedBackground.length; i++) {
            int x = i % width;
            int y = i / width;

            // A. Si c'est un mur -> Couleur du mur
            if (model.isObstacle(x, y)) {
                cachedBackground[i] = wallColor;
            } 
            // B. Si c'est vide -> Couleur de l'image ou du thème
            else {
                if (bgReader != null) {
                    // Calcul précis (lourd, mais fait une seule fois ici)
                    int imgX = (int) (x * bgW / width);
                    int imgY = (int) (y * bgH / height);
                    if (imgX >= bgW) imgX = (int)bgW - 1;
                    if (imgY >= bgH) imgY = (int)bgH - 1;
                    cachedBackground[i] = bgReader.getArgb(imgX, imgY);
                } else {
                    // Pas d'image : gestion Algérie ou couleur unie
                    if (theme == MapTheme.ALGERIA) {
                        cachedBackground[i] = (x < width / 2) ? 0xFF006633 : 0xFFFFFFFF;
                    } else {
                        cachedBackground[i] = fallbackColor;
                    }
                }
            }
        }
        System.out.println("Background pré-calculé et mis en cache.");
    }

    public Canvas getCanvas() { return canvas; }
    public void toggleDebug() { this.debugMode = !this.debugMode; }

    /**
     * Boucle de rendu optimisée.
     */
    public void render(double fps) {
        long startRender = System.nanoTime();

        int width = model.getWidth();
        int height = model.getHeight();

        // 1. REINITIALISATION ULTRA-RAPIDE
        // Au lieu de recalculer, on copie le cache dans l'image actuelle
        // System.arraycopy est une fonction native très rapide (C++)
        System.arraycopy(cachedBackground, 0, rawPixels, 0, cachedBackground.length);

        // 2. RENDU DES PARTICULES (Seulement ce qui bouge !)
        for (Player p : model.getAllPlayers()) {
            int baseColor = p.getColorInt(); 
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                // Vérification rapide des limites
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    int idx = py * width + px;
                    // On dessine la particule par-dessus le fond
                    rawPixels[idx] = applyLighting(baseColor, part.getLife());
                }
            }
        }

        // 3. ENVOI A LA CARTE GRAPHIQUE
        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
        // 4. UI & CURSEURS
        for (Player p : model.getAllPlayers()) drawCursor(p);
        
        long endRender = System.nanoTime();
        this.lastRenderTimeMs = (endRender - startRender) / 1_000_000.0;

        if (debugMode) drawDebugInfo(fps);
        drawHUD();
        checkAndDrawVictory();
    }

    // --- (Le reste des méthodes ne change pas) ---

    private void drawDebugInfo(double fps) {
        gc.setFill(Color.WHITE); 
        gc.setFont(new Font("Monospaced", 14));
        gc.setTextAlign(TextAlignment.LEFT);
        String info = String.format("FPS: %.1f | Render: %.2f ms", fps, lastRenderTimeMs);
        gc.fillText(info, 10, 60);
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
        gc.setFill(intToColor(players[1].getColorInt()).darker());
        gc.fillRect(0, 0, w, hudH);
        gc.setFill(intToColor(players[0].getColorInt()).darker());
        gc.fillRect(0, 0, w * ratio, hudH);
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        gc.fillText("ROUGE: " + c0, 15, 20);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText("VERT: " + c1, w - 15, 20);
        gc.setTextAlign(TextAlignment.LEFT); // Reset align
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
        gc.setStroke(Color.BLACK); gc.setLineWidth(3); gc.strokeOval(cx - 10, cy - 10, 20, 20);
        gc.setStroke(intToColor(p.getColorInt())); gc.setLineWidth(2); gc.strokeOval(cx - 10, cy - 10, 20, 20);
    }

    private int applyLighting(int color, int life) {
        if (life >= GameModel.ENERGIE_MAX) return color;
        int a = (color >> 24) & 0xFF;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        double ratio = 0.2 + (0.8 * ((double)life / GameModel.ENERGIE_MAX));
        r = (int)(r * ratio);
        g = (int)(g * ratio);
        b = (int)(b * ratio);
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