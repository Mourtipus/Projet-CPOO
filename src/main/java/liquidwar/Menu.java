package liquidwar;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import java.io.InputStream;

public class Menu {
    private final StackPane container;
    private final LiquidWarApp app;
    private final int width, height;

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
            InputStream is = getClass().getResourceAsStream("/background.png");
            if (is != null) {
                Image bgImage = new Image(is);
                ImageView bgView = new ImageView(bgImage);
                bgView.setFitWidth(width);
                bgView.setFitHeight(height);
                bgView.setPreserveRatio(false);
                container.getChildren().add(bgView);
            } else {
                container.setStyle("-fx-background-color: #0a0a0a;");
            }
        } catch (Exception e) {
            container.setStyle("-fx-background-color: #0a0a0a;");
        }
    }

    private void setupButtons() {
        VBox menuBox = new VBox(15);
        menuBox.setAlignment(Pos.CENTER);

        Text title = new Text("LIQUID WAR");
        title.setFont(Font.font("Arial", FontWeight.BOLD, width / 20.0));
        title.setFill(Color.LIME);

        // 🔹 Champ IP Hamachi
        TextField ipField = new TextField();
        ipField.setPromptText("IP Hamachi de l'hôte (ex: 25.xxx.xxx.xxx)");
        ipField.setMaxWidth(width / 4.0);
        ipField.setStyle(
            "-fx-background-color: rgba(20,20,20,0.9);" +
            "-fx-text-fill: white;" +
            "-fx-border-color: lime;"
        );

        Button btnSolo = createMenuButton("MODE SOLO");
        Button btnMulti = createMenuButton("MULTI LOCAL");
        Button btnHost = createMenuButton("CRÉER SERVEUR (HÔTE)");
        Button btnJoin = createMenuButton("REJOINDRE (HAMACHI)");

        btnSolo.setOnAction(e -> app.startSoloGame());
        btnMulti.setOnAction(e -> app.startLocalMultiplayer());

        // 🌐 Hôte
        btnHost.setOnAction(e -> {
            btnHost.setText("ATTENTE JOUEUR...");
            btnHost.setDisable(true);
            app.startOnlineHost();
        });

        // 🌐 Client Hamachi
        btnJoin.setOnAction(e -> {
            String ip = ipField.getText().trim();
            if (ip.isEmpty()) return;

            btnJoin.setText("CONNEXION...");
            btnJoin.setDisable(true);
            app.startOnlineJoin(ip);
        });

        menuBox.getChildren().addAll(
            title,
            ipField,
            btnSolo,
            btnMulti,
            btnHost,
            btnJoin
        );

        container.getChildren().add(menuBox);
    }

    private Button createMenuButton(String name) {
        Button btn = new Button(name);
        btn.setPrefWidth(width / 4.0);
        btn.setStyle(
            "-fx-background-color: rgba(30,30,30,0.9);" +
            "-fx-text-fill: white;" +
            "-fx-border-color: lime;" +
            "-fx-cursor: hand;"
        );
        btn.setOnMouseEntered(e ->
            btn.setStyle("-fx-background-color: lime; -fx-text-fill: black;")
        );
        btn.setOnMouseExited(e ->
            btn.setStyle(
                "-fx-background-color: rgba(30,30,30,0.9);" +
                "-fx-text-fill: white;" +
                "-fx-border-color: lime;"
            )
        );
        return btn;
    }

    public StackPane getRoot() {
        return container;
    }
}
