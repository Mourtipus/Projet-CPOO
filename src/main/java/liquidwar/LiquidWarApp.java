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

public class LiquidWarApp extends Application {
    
    public static final int LOGIC_WIDTH = 1400;
    public static final int LOGIC_HEIGHT = 700;

    private int windowWidth, windowHeight;
    private StackPane rootContainer;
    private Scene mainScene;
    private AnimationTimer gameLoop;
    private final Set<KeyCode> pressedKeys = new HashSet<>();
    
    // GESTIONNAIRE RÉSEAU (Ajout de ton ami)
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

        stage.setTitle("Liquid War - L3 Project");
        stage.setScene(mainScene);
        stage.setMaximized(true); 
        showMenu();
        stage.show();
    }

    public void showMenu() {
        if (gameLoop != null) { gameLoop.stop(); gameLoop = null; }
        if (network != null) { network.stop(); network = null; } // On coupe le réseau si on revient au menu
        
        Menu menu = new Menu(this, windowWidth, windowHeight);
        rootContainer.getChildren().setAll(menu.getRoot());
    }

    // --- NAVIGATION ---

    public void showMapSelection(int numPlayers) {
        MapMenu mapMenu = new MapMenu(this, windowWidth, windowHeight, numPlayers);
        rootContainer.getChildren().setAll(mapMenu.getRoot());
    }

    // --- PARTIE RÉSEAU (De ton ami) ---

    public void startOnlineHost() {
        network = new NetworkManager();
        new Thread(() -> {
            try {
                int seed = new Random().nextInt();
                network.host(); 
                network.sendInitialSeed(seed);
                network.startListening();
                // En ligne, on force la map RANDOM pour l'instant pour assurer la synchro
                Platform.runLater(() -> startGame("RANDOM", 2, true, true, seed));
            } catch (Exception e) {
                Platform.runLater(() -> { System.err.println("Erreur Host"); showMenu(); });
            }
        }).start();
    }

    public void startOnlineJoin() {
        network = new NetworkManager();
        new Thread(() -> {
            try {
                network.connect("localhost"); // Ou IP
                int seed = network.receiveInitialSeed();
                network.startListening();
                Platform.runLater(() -> startGame("RANDOM", 2, true, false, seed));
            } catch (Exception e) {
                Platform.runLater(() -> { System.err.println("Erreur Join"); showMenu(); });
            }
        }).start();
    }

    // --- MOTEUR DE JEU UNIFIÉ ---

    // Appelé par le MapMenu (Solo/Local) -> On génère une seed aléatoire
    public void startGame(String mapName, int numPlayers) {
        startGame(mapName, numPlayers, false, false, new Random().nextInt());
    }

    // Méthode principale qui gère tout (Local et Réseau)
    private void startGame(String mapName, int numPlayers, boolean isNetwork, boolean isHost, int seed) {
        GameModel model = new GameModel(LOGIC_WIDTH, LOGIC_HEIGHT, mapName, numPlayers, isNetwork, seed);
        GameView view = new GameView(model);
        Canvas canvas = view.getCanvas();

        canvas.setScaleX((double) windowWidth / LOGIC_WIDTH);
        canvas.setScaleY((double) windowHeight / LOGIC_HEIGHT);
        rootContainer.getChildren().setAll(canvas);

        // ID du joueur local (0 en solo/host, 1 si client réseau)
        final int localId = (isNetwork && !isHost) ? 1 : 0;
        final int remoteId = (localId == 0) ? 1 : 0;

        // Souris
        canvas.setOnMouseMoved(e -> model.setCursor(localId, (int) e.getX(), (int) e.getY()));
        canvas.setOnMouseDragged(e -> model.setCursor(localId, (int) e.getX(), (int) e.getY()));

        mainScene.setOnKeyPressed(e -> {
            pressedKeys.add(e.getCode());
            if (e.getCode() == KeyCode.D) view.toggleDebug();
            if (e.getCode() == KeyCode.ESCAPE) showMenu();
        });

        gameLoop = new AnimationTimer() {
            long lastTime = 0;
            @Override
            public void handle(long now) {
                if (lastTime == 0) { lastTime = now; return; }
                if (!rootContainer.getChildren().contains(canvas)) { this.stop(); return; }

                double elapsedSeconds = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;
                double fps = 1.0 / elapsedSeconds;

                // --- LOGIQUE RÉSEAU ---
                if (isNetwork && network != null) {
                    // Envoi de ma position
                    network.sendCursor(model.getPlayer(localId).getCursorX(), model.getPlayer(localId).getCursorY());
                    // Réception de la position adverse
                    model.setCursor(remoteId, network.remoteX, network.remoteY);
                } 
                // --- LOGIQUE LOCALE ---
                else {
                    updateKeyboardPlayers(model, numPlayers);
                }

                model.update();
                view.render(fps);
            }
        };
        gameLoop.start();
    }

    private void updateKeyboardPlayers(GameModel model, int numPlayers) {
        int speed = 10;
        // ... (Ton code clavier habituel pour J2, J3, J4) ...
        // Je le remets pas en entier pour gagner de la place, copie ton bloc "processKeyboard" ici
        // C'est exactement le même que dans ton fichier précédent
        if (numPlayers > 1) { 
             if (numPlayers > 2 || (numPlayers == 2 && (pressedKeys.contains(KeyCode.UP) || pressedKeys.contains(KeyCode.LEFT)))) {
                int nx = model.getPlayer(1).getCursorX(), ny = model.getPlayer(1).getCursorY();
                if (pressedKeys.contains(KeyCode.UP)) ny -= speed; if (pressedKeys.contains(KeyCode.DOWN)) ny += speed;
                if (pressedKeys.contains(KeyCode.LEFT)) nx -= speed; if (pressedKeys.contains(KeyCode.RIGHT)) nx += speed;
                model.setCursor(1, nx, ny);
             }
        }
        if (numPlayers > 2) {
            int nx = model.getPlayer(2).getCursorX(), ny = model.getPlayer(2).getCursorY();
            if (pressedKeys.contains(KeyCode.Z) || pressedKeys.contains(KeyCode.W)) ny -= speed;
            if (pressedKeys.contains(KeyCode.S)) ny += speed;
            if (pressedKeys.contains(KeyCode.Q) || pressedKeys.contains(KeyCode.A)) nx -= speed;
            if (pressedKeys.contains(KeyCode.D)) nx += speed;
            model.setCursor(2, nx, ny);
        }
        if (numPlayers > 3) {
            int nx = model.getPlayer(3).getCursorX(), ny = model.getPlayer(3).getCursorY();
            if (pressedKeys.contains(KeyCode.I)) ny -= speed; if (pressedKeys.contains(KeyCode.K)) ny += speed;
            if (pressedKeys.contains(KeyCode.J)) nx -= speed; if (pressedKeys.contains(KeyCode.L)) nx += speed;
            model.setCursor(3, nx, ny);
        }
    }

    public static void main(String[] args) { launch(args); }
}