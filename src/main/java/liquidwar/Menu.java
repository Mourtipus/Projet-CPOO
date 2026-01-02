package liquidwar;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import java.io.InputStream;

/**
 * Interface du menu principal.
 * Permet désormais de lancer le mode Multijoueur Local.
 */
public class Menu {

    private final StackPane container;
    private final LiquidWarApp app;
    private final int width;
    private final int height;

    public Menu(LiquidWarApp app, int width, int height) {
        this.app = app;
        this.width = width;
        this.height = height;
        this.container = new StackPane();
        
        setupBackground();
        setupButtons();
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
                container.setStyle("-fx-background-color: linear-gradient(to bottom, #1a1a1a, #000000);");
            }
        } catch (Exception e) {
            container.setStyle("-fx-background-color: #0a0a0a;");
        }
    }

    private void setupButtons() {
        VBox menuBox = new VBox(25);
        menuBox.setAlignment(Pos.CENTER);

        Text title = new Text("LIQUID WAR");
        title.setFont(Font.font("Arial", FontWeight.BOLD, width / 18.0));
        title.setFill(Color.LIME);
        title.setStroke(Color.BLACK);
        title.setStrokeWidth(2);

        Button btnSolo = createMenuButton("MODE SOLO");
        Button btnMulti = createMenuButton("MULTIJOUEUR LOCAL");
        Button btnSettings = createMenuButton("PARAMÈTRES");

        btnSolo.setOnAction(e -> app.showMapSelection(2));
        btnMulti.setOnAction(e -> app.showMapSelection(4));
        
        btnSettings.setDisable(true);

        menuBox.getChildren().addAll(title, btnSolo, btnMulti, btnSettings);
        container.getChildren().add(menuBox);
    }

    private Button createMenuButton(String name) {
        Button btn = new Button(name);
        btn.setPrefWidth(width / 5.0);
        btn.setStyle("-fx-background-color: rgba(40, 40, 40, 0.8); -fx-text-fill: white; " +
                     "-fx-font-size: 18px; -fx-border-color: #00ff00; -fx-border-width: 2px; -fx-cursor: hand;");
        
        btn.setOnMouseEntered(e -> btn.setStyle("-fx-background-color: #00ff00; -fx-text-fill: black; -fx-font-size: 18px;"));
        btn.setOnMouseExited(e -> btn.setStyle("-fx-background-color: rgba(40, 40, 40, 0.8); -fx-text-fill: white; " +
                                               "-fx-font-size: 18px; -fx-border-color: #00ff00; -fx-border-width: 2px;"));
        return btn;
    }

    public StackPane getRoot() {
        return container;
    }
}