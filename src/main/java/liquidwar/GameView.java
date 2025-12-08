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

    public Canvas getCanvas() {
        return canvas;
    }

    public void render() {
        int width = model.getWidth();
        int height = model.getHeight();
    
        int colorWall = 0xFFFF8000; 
        int colorReste = 0xFF000000;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                if (model.isObstacle(x, y)) {
                    rawPixels[index] = colorWall;
                } else {
                    rawPixels[index] = colorReste;
                }
            }
        }
        pixelWriter.setPixels(0, 0, width, height, 
            PixelFormat.getIntArgbInstance(), rawPixels, 0, width);
        gc.drawImage(bufferImage, 0, 0);
        drawCursor();
    }

    private void drawCursor() {
        int cx = model.getCursorX();
        int cy = model.getCursorY();
        
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(2);
        gc.strokeLine(cx - 10, cy, cx + 10, cy);
        gc.strokeLine(cx, cy - 10, cx, cy + 10);
    }
}