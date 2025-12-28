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
        int colorWall = 0xFFFF8000;
        int colorBlack = 0xFF000000;

        // 1. Fond (Murs)
        for (int i = 0; i < rawPixels.length; i++) {
            if (model.isObstacle(i % width, i / width)) {
                rawPixels[i] = colorWall;
            } else {
                rawPixels[i] = colorBlack;
            }
        }

        // 2. Particules de TOUS les joueurs
        for (Player p : model.getAllPlayers()) {
            int pColor = p.getColorInt();
            
            for (Particle part : p.getParticles()) {
                int px = part.getX();
                int py = part.getY();
                if (px >= 0 && px < width && py >= 0 && py < height) {
                    rawPixels[py * width + px] = pColor;
                }
            }
        }

        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        
        // 3. Dessiner les curseurs de tous les joueurs
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }
    }

    private void drawCursor(Player p) {
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        gc.setStroke(intToColor(p.getColorInt())); // Couleur du joueur
        gc.setLineWidth(2);
        gc.strokeLine(cx - 10, cy, cx + 10, cy);
        gc.strokeLine(cx, cy - 10, cx, cy + 10);
    }

    private Color intToColor(int argb) { //pour passer des données en int a une vrai couleur (on passe plus par javafx)
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Color.rgb(r, g, b);
    }
}