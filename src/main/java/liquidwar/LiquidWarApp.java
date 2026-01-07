package liquidwar;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Contrôleur principal gérant le threading réseau et le déterminisme.
 */
public class LiquidWarApp extends Application {
    
    public static final int LOGIC_WIDTH = 1400;
    public static final int LOGIC_HEIGHT = 700;

    private int windowWidth, windowHeight;
    private StackPane rootContainer;
    private Scene mainScene;
    private final Set<KeyCode> pressedKeys = new HashSet<>();
    private NetworkManager network;

    @Override
    public void start(Stage stage) {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        this.windowWidth = (int) bounds.getWidth();
        this.windowHeight = (int) bounds.getHeight();

        this.rootContainer = new StackPane();
        this.mainScene = new Scene(rootContainer, windowWidth, windowHeight);

        mainScene.setOnKeyPressed(e -> pressedKeys.add(e.getCode()));
        mainScene.setOnKeyReleased(e -> pressedKeys.remove(e.getCode()));

        stage.setTitle("Liquid War - Mode Réseau");
        stage.setScene(mainScene);
        stage.setMaximized(true); 
        showMenu();
        stage.show();
    }

    public void showMenu() {
        if (network != null) network.stop();
        network = null;
        Menu menu = new Menu(this, windowWidth, windowHeight);
        rootContainer.getChildren().setAll(menu.getRoot());
    }

    // --- LOGIQUE RÉSEAU CORRIGÉE ---

    public void startOnlineHost() {
        network = new NetworkManager();
        // Correction : On lance dans un Thread pour ne pas figer la fenêtre
        new Thread(() -> {
            try {
                int seed = new Random().nextInt();
                network.host(); 
                network.sendInitialSeed(seed);
                network.startListening();
                
                // On revient sur le thread JavaFX pour lancer l'affichage
                Platform.runLater(() -> runGame(2, true, true, seed));
            } catch (Exception e) {
                Platform.runLater(() -> {
                    System.err.println("Échec création serveur.");
                    showMenu();
                });
            }
        }).start();
    }

    public void startOnlineJoin() {
        network = new NetworkManager();
        new Thread(() -> {
            try {
                network.connect("localhost");
                int seed = network.receiveInitialSeed();
                network.startListening();
                
                Platform.runLater(() -> runGame(2, true, false, seed));
            } catch (Exception e) {
                Platform.runLater(() -> {
                    System.err.println("Échec connexion.");
                    showMenu();
                });
            }
        }).start();
    }

    public void startSoloGame() { runGame(4, false, false, new Random().nextInt()); }
    public void startLocalMultiplayer() { runGame(4, true, false, new Random().nextInt()); }

    private void runGame(int numPlayers, boolean isMulti, boolean isHost, int seed) {
        // Le modèle reçoit la seed pour que les deux instances soient identiques
        GameModel model = new GameModel(LOGIC_WIDTH, LOGIC_HEIGHT, numPlayers, isMulti, seed);
        GameView gameView = new GameView(model);
        Canvas canvas = gameView.getCanvas();

        canvas.setScaleX((double) windowWidth / LOGIC_WIDTH);
        canvas.setScaleY((double) windowHeight / LOGIC_HEIGHT);
        rootContainer.getChildren().setAll(canvas);

        final int localId = (network != null && !isHost) ? 1 : 0;
        final int remoteId = (localId == 0) ? 1 : 0;

        canvas.setOnMouseMoved(e -> model.setCursor(localId, (int) e.getX(), (int) e.getY()));
        canvas.setOnMouseDragged(e -> model.setCursor(localId, (int) e.getX(), (int) e.getY()));

        new AnimationTimer() {
            private long lastTime = 0;
            @Override
            public void handle(long now) {
                if (lastTime == 0) { lastTime = now; return; }
                if (!rootContainer.getChildren().contains(canvas)) { this.stop(); return; }

                if (network != null) {
                    network.sendCursor(model.getPlayer(localId).getCursorX(), model.getPlayer(localId).getCursorY());
                    model.setCursor(remoteId, network.remoteX, network.remoteY);
                }

                if (isMulti && network == null) updateKeyboardPlayers(model, numPlayers);
                if (pressedKeys.contains(KeyCode.ESCAPE)) showMenu();

                model.update();
                gameView.render(1_000_000_000.0 / (now - lastTime));
                lastTime = now;
            }
        }.start();
    }

    private void updateKeyboardPlayers(GameModel model, int n) {
        int s = 6;
        if (n >= 2) {
            int nx = model.getPlayer(1).getCursorX(), ny = model.getPlayer(1).getCursorY();
            if (pressedKeys.contains(KeyCode.UP)) ny -= s; if (pressedKeys.contains(KeyCode.DOWN)) ny += s;
            if (pressedKeys.contains(KeyCode.LEFT)) nx -= s; if (pressedKeys.contains(KeyCode.RIGHT)) nx += s;
            model.setCursor(1, nx, ny);
        }
    }

    public static void main(String[] args) { launch(args); }
}