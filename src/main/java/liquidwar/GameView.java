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
        int colorBlack = 0xFF000000;

        // 1. Fond (Plus de mur : tout en noir)
        for (int i = 0; i < rawPixels.length; i++) {
            rawPixels[i] = colorBlack;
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
        
        // 3. Dessiner les curseurs
        for (Player p : model.getAllPlayers()) {
            drawCursor(p);
        }

        // 4. Ticket 12 : Affichage du HUD (Barre de score)
        drawHUD();

        // 5. Ticket 14 : Vérification et affichage de la victoire
        checkAndDrawVictory();
    }

    /**
     * Dessine l'interface de score en haut de l'écran.
     */
    private void drawHUD() {
        Player[] players = model.getAllPlayers();
        if (players.length < 2) return;

        int count0 = players[0].getParticles().size();
        int count1 = players[1].getParticles().size();
        int total = count0 + count1;

        if (total == 0) return;

        double viewWidth = canvas.getWidth();
        double hudHeight = 30;
        
        // Calcul du ratio pour la barre
        double ratio0 = (double) count0 / total;

        // Dessin du fond de la barre (Joueur Vert)
        gc.setFill(players[1].getColor().darker());
        gc.fillRect(0, 0, viewWidth, hudHeight);

        // Dessin de la partie Joueur Rouge
        gc.setFill(players[0].getColor().darker());
        gc.fillRect(0, 0, viewWidth * ratio0, hudHeight);

        // Ajout d'une bordure fine sous le HUD
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(1);
        gc.strokeLine(0, hudHeight, viewWidth, hudHeight);

        // Affichage des textes de score
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        gc.setTextAlign(TextAlignment.LEFT);
        
        // Score Rouge (à gauche)
        gc.fillText("ROUGE: " + count0, 15, 20);
        
        // Score Vert (à droite)
        String greenText = "VERT: " + count1;
        gc.fillText(greenText, viewWidth - 100, 20);
    }

    /**
     * Ticket 14 : Affiche un message de victoire si un joueur n'a plus de particules.
     */
    private void checkAndDrawVictory() {
        Player[] players = model.getAllPlayers();
        if (players.length < 2) return;

        int count0 = players[0].getParticles().size();
        int count1 = players[1].getParticles().size();

        // Si l'un des deux compteurs tombe à zéro, la partie est finie
        if (count0 == 0 || count1 == 0) {
            String winnerName = (count0 > 0) ? "ROUGE" : "VERT";
            Color winnerColor = (count0 > 0) ? players[0].getColor() : players[1].getColor();

            double w = canvas.getWidth();
            double h = canvas.getHeight();

            // Overlay semi-transparent
            gc.setFill(Color.rgb(0, 0, 0, 0.7));
            gc.fillRect(0, 0, w, h);

            // Texte de Victoire
            gc.setFill(winnerColor);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 40));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.fillText("VICTOIRE " + winnerName + " !", w / 2, h / 2 - 20);

            // Sous-titre
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", FontWeight.NORMAL, 18));
            gc.fillText("Toutes les particules ont été converties.", w / 2, h / 2 + 30);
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
}