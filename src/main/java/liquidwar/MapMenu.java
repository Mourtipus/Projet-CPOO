package liquidwar;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.TilePane; // On change VBox pour TilePane (Grille)
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import static java.util.Map.entry;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class MapMenu {

    private final StackPane container;
    private final LiquidWarApp app;
    private final int width;
    private final int height;
    private final int numPlayers;

    // Liste des cartes
    private static final Map<String, String> AVAILABLE_MAPS = Map.ofEntries(
        entry("Drapeau Algérie 🇩🇿", "level1.txt"),
        entry("Tour Eiffel 🇫🇷",     "eiffel.txt"), // <--- NOUVELLE MAP
        entry("Le Colisée 🏛️",      "arena.txt"),
        entry("Space Invader 👾",   "invader.txt"),
        entry("Le Sablier ⏳",      "sablier.txt"),
        entry("Shuriken ⚔️",        "shuriken.txt"),
        entry("Labyrinthe 🌀",      "labyrinthe.txt"),
        entry("Aléatoire 🎲",       "RANDOM")
    );

    public MapMenu(LiquidWarApp app, int width, int height, int numPlayers) {
        this.app = app;
        this.width = width;
        this.height = height;
        this.numPlayers = numPlayers;
        this.container = new StackPane();
        
        setupBackground();
        setupLayout();
    }

    private void setupBackground() {
        try {
            InputStream is = getClass().getResourceAsStream("/image/background.png");
            if (is == null) is = getClass().getResourceAsStream("/background.png");
            if (is != null) {
                Image bgImage = new Image(is);
                ImageView bgView = new ImageView(bgImage);
                bgView.setFitWidth(width);
                bgView.setFitHeight(height);
                bgView.setPreserveRatio(false);        
                container.getChildren().add(bgView);
            } else {
                container.setStyle("-fx-background-color: #1a1a1a;");
            }
        } catch (Exception e) {
            container.setStyle("-fx-background-color: #0a0a0a;");
        }
    }

    private void setupLayout() {
        VBox mainLayout = new VBox(30);
        mainLayout.setAlignment(Pos.CENTER);

        // Titre
        Text title = new Text("SÉLECTIONNEZ VOTRE TERRAIN");
        title.setFont(Font.font("Arial", FontWeight.BOLD, width / 25.0));
        title.setFill(Color.WHITE);
        title.setStroke(Color.LIME);
        title.setStrokeWidth(1);

        // Grille pour afficher les cartes (TilePane permet de les mettre côte à côte)
        TilePane mapGrid = new TilePane();
        mapGrid.setAlignment(Pos.CENTER);
        mapGrid.setHgap(20);
        mapGrid.setVgap(20);
        mapGrid.setPrefColumns(3); // 3 cartes par ligne max

        // Génération des "Cartes Visuelles"
        for (Map.Entry<String, String> entry : AVAILABLE_MAPS.entrySet()) {
            String mapName = entry.getKey();
            String fileName = entry.getValue();

            Button mapButton = createMapCard(mapName, fileName);
            mapButton.setOnAction(e -> app.startGame(fileName, numPlayers));
            
            mapGrid.getChildren().add(mapButton);
        }

        // Bouton Retour
        Button btnBack = new Button("RETOUR");
        btnBack.setPrefWidth(200);
        btnBack.setStyle("-fx-background-color: rgba(100, 0, 0, 0.8); -fx-text-fill: white; -fx-font-size: 18px; -fx-cursor: hand; -fx-border-color: white;");
        btnBack.setOnAction(e -> app.showMenu());

        mainLayout.getChildren().addAll(title, mapGrid, btnBack);
        container.getChildren().add(mainLayout);
    }

    // --- CRÉATION DU BOUTON "IMAGE" ---
    private Button createMapCard(String name, String fileName) {
        // 1. Générer l'image
        Image thumbnail = generateThumbnail(fileName);
        ImageView view = new ImageView(thumbnail);
        view.setFitWidth(200);
        view.setFitHeight(120);
        view.setPreserveRatio(false); // On force la taille

        // 2. Créer le bouton
        Button btn = new Button(name, view);
        
        // Configuration du style (Texte en dessous de l'image)
        btn.setContentDisplay(ContentDisplay.TOP);
        btn.setStyle("-fx-background-color: rgba(30, 30, 30, 0.9); -fx-text-fill: white; -fx-font-size: 16px; " +
                     "-fx-border-color: #555; -fx-border-width: 2px; -fx-cursor: hand;");
        
        // Effets de survol
        btn.setOnMouseEntered(e -> {
            btn.setStyle("-fx-background-color: #333; -fx-text-fill: #00ff00; -fx-font-size: 16px; " +
                         "-fx-border-color: #00ff00; -fx-border-width: 2px; -fx-cursor: hand;");
            view.setOpacity(1.0);
        });
        
        btn.setOnMouseExited(e -> {
            btn.setStyle("-fx-background-color: rgba(30, 30, 30, 0.9); -fx-text-fill: white; -fx-font-size: 16px; " +
                         "-fx-border-color: #555; -fx-border-width: 2px;");
            view.setOpacity(0.8); // Petit effet visuel
        });

        return btn;
    }

    // --- GÉNÉRATEUR DE MINIATURES ---
    private Image generateThumbnail(String mapName) {
        int w = 100; // Taille interne de la génération
        int h = 60;
        WritableImage img = new WritableImage(w, h);
        PixelWriter pw = img.getPixelWriter();

        // CAS 1 : MAP ALÉATOIRE (On génère du bruit visuel)
        if (mapName.equals("RANDOM")) {
            Random r = new Random();
            for(int y=0; y<h; y++) {
                for(int x=0; x<w; x++) {
                    // Gris bruité
                    if(r.nextDouble() > 0.8) pw.setArgb(x, y, 0xFF808080);
                    else pw.setArgb(x, y, 0xFF202020);
                }
            }
            return img;
        }

        // CAS 2 : MAP FICHIER TEXTE (On lit le vrai fichier !)
        try {
            String path = "/Maps/" + mapName;
            InputStream is = getClass().getResourceAsStream(path);
            if (is == null) return img; // Image noire si erreur

            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) lines.add(line);

            if (lines.isEmpty()) return img;

            int textH = lines.size();
            int textW = lines.get(0).length();
            
            // Couleurs du thème (On simule le thème Algérie si c'est level1)
            int wallColor = 0xFFD21034; // Rouge
            int bgLeft    = 0xFF006633; // Vert
            int bgRight   = 0xFFFFFFFF; // Blanc

            for(int y=0; y<h; y++) {
                for(int x=0; x<w; x++) {
                    // Règle de 3 pour lire le caractère
                    int tx = (x * textW) / w;
                    int ty = (y * textH) / h;
                    
                    if (ty < textH && tx < lines.get(ty).length()) {
                        char c = lines.get(ty).charAt(tx);
                        if (c == '#') {
                            pw.setArgb(x, y, wallColor);
                        } else {
                            if (mapName.contains("level1") && x < w/2) pw.setArgb(x, y, bgLeft);
                            else if (mapName.contains("level1")) pw.setArgb(x, y, bgRight);
                            else pw.setArgb(x, y, 0xFF000000); // Noir par défaut
                        }
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return img;
    }

    public StackPane getRoot() { return container; }
}