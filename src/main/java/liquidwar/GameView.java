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
    private final Canvas canvas;
    private final GraphicsContext gc;
    private final WritableImage bufferImage;
    private final PixelWriter pixelWriter;
    private final int[] rawPixels; 

    public GameView(int width, int height) {
        this.canvas = new Canvas(width, height);
        this.gc = canvas.getGraphicsContext2D();
        this.bufferImage = new WritableImage(width, height);
        this.pixelWriter = bufferImage.getPixelWriter();
        this.rawPixels = new int[width * height];
    }

    public Canvas getCanvas() { return canvas; }

    public void render(GameState state) {
        int w = state.width(), h = state.height();

        // 1. Fond (Murs Oranges)
        for (int i = 0; i < rawPixels.length; i++) {
            rawPixels[i] = state.obstacles()[i] ? 0xFFFF8000 : 0xFF000000;
        }

        // 2. Particules avec Luminosité
        for (Player p : state.players()) {
            int baseColor = p.colorInt();
            for (Particle part : p.particles()) {
                int idx = part.y() * w + part.x();
                if (idx >= 0 && idx < rawPixels.length) {
                    rawPixels[idx] = applyLighting(baseColor, part.life());
                }
            }
        }

        pixelWriter.setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), rawPixels, 0, w);
        gc.drawImage(bufferImage, 0, 0);
        
        // 3. HUD et Viseurs
        drawHUD(state);
        for (Player p : state.players()) drawCursor(p);
        if (state.gameOver()) drawVictory(state);
    }

    private void drawHUD(GameState state) {
        Player p0 = state.players().get(0), p1 = state.players().get(1);
        int c0 = p0.particles().size(), c1 = p1.particles().size();
        double w = canvas.getWidth();
        double ratio = (double) c0 / (c0 + c1 + 1);

        gc.setFill(p1.color().darker());
        gc.fillRect(0, 0, w, 30);
        gc.setFill(p0.color().darker());
        gc.fillRect(0, 0, w * ratio, 30);
        
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.fillText("ROUGE: " + c0, 15, 20);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText("VERT: " + c1, w - 15, 20);
    }

    private void drawVictory(GameState state) {
        gc.setFill(Color.rgb(0, 0, 0, 0.7));
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 40));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("VICTOIRE JOUEUR " + (state.winnerId() == 0 ? "ROUGE" : "VERT"), canvas.getWidth()/2, canvas.getHeight()/2);
    }

    private void drawCursor(Player p) {
        gc.setStroke(p.color());
        gc.setLineWidth(2);
        gc.strokeLine(p.cursorX()-10, p.cursorY(), p.cursorX()+10, p.cursorY());
        gc.strokeLine(p.cursorX(), p.cursorY()-10, p.cursorX(), p.cursorY()+10);
    }

    private int applyLighting(int color, int life) {
        double b = 0.3 + (0.7 * ((double)life / 100.0));
        int a = (color >> 24) & 0xFF, r = (int)(((color >> 16) & 0xFF) * b), g = (int)(((color >> 8) & 0xFF) * b), bl = (int)((color & 0xFF) * b);
        return (a << 24) | (r << 16) | (g << 8) | bl;
    }
}