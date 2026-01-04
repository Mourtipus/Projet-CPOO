package liquidwar;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import java.util.HashSet;
import java.util.Set;

public class LiquidWarApp extends Application {
    
    public static final int LOGIC_WIDTH = 1400;
    public static final int LOGIC_HEIGHT = 700;

    private int windowWidth;
    private int windowHeight;
    private StackPane rootContainer;
    private Scene mainScene;
    private final Set<KeyCode> pressedKeys = new HashSet<>();

    @Override
    public void start(Stage stage) {
        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        this.windowWidth = (int) visualBounds.getWidth();
        this.windowHeight = (int) visualBounds.getHeight();

        this.rootContainer = new StackPane();
        this.mainScene = new Scene(rootContainer, windowWidth, windowHeight);

        mainScene.setOnKeyPressed(e -> pressedKeys.add(e.getCode()));
        mainScene.setOnKeyReleased(e -> pressedKeys.remove(e.getCode()));

        stage.setTitle("Liquid War - L3 Project");
        stage.setScene(mainScene);
        stage.setMaximized(true); 
        stage.show();

        showMenu();
    }

    public void showMenu() {
        Menu menu = new Menu(this, windowWidth, windowHeight);
        rootContainer.getChildren().setAll(menu.getRoot());
    }

    public void startSoloGame() {
        runGame(4, false);
    }

    public void startLocalMultiplayer() {
        runGame(4, true); 
    }

    private void runGame(int numPlayers, boolean isMultiplayer) {
        GameModel model = new GameModel(LOGIC_WIDTH, LOGIC_HEIGHT, numPlayers, isMultiplayer);
        GameView gameView = new GameView(model);
        Canvas canvas = gameView.getCanvas();

        canvas.setScaleX((double) windowWidth / LOGIC_WIDTH);
        canvas.setScaleY((double) windowHeight / LOGIC_HEIGHT);

        rootContainer.getChildren().setAll(canvas);

        canvas.setOnMouseMoved(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        canvas.setOnMouseDragged(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));

        new AnimationTimer() {
            private long lastTime = 0;
            @Override
            public void handle(long now) {
                if (lastTime == 0) { lastTime = now; return; }
                if (!rootContainer.getChildren().contains(canvas)) {
                    this.stop();
                    return;
                }
                double fps = 1_000_000_000.0 / (now - lastTime);
                lastTime = now;

                // On n'active les touches clavier que si on est en mode multijoueur
                if (isMultiplayer) {
                    updateKeyboardPlayers(model, numPlayers);
                } else if (pressedKeys.contains(KeyCode.ESCAPE)) {
                    showMenu();
                }

                model.update();
                gameView.render(fps);
            }
        }.start();
    }

    private void updateKeyboardPlayers(GameModel model, int numPlayers) {
        int speed = 6;
        if (numPlayers >= 2) {
            int nx = model.getPlayer(1).getCursorX(), ny = model.getPlayer(1).getCursorY();
            if (pressedKeys.contains(KeyCode.UP)) ny -= speed;
            if (pressedKeys.contains(KeyCode.DOWN)) ny += speed;
            if (pressedKeys.contains(KeyCode.LEFT)) nx -= speed;
            if (pressedKeys.contains(KeyCode.RIGHT)) nx += speed;
            model.setCursor(1, nx, ny);
        }
        if (numPlayers >= 3) {
            int nx = model.getPlayer(2).getCursorX(), ny = model.getPlayer(2).getCursorY();
            if (pressedKeys.contains(KeyCode.Z) || pressedKeys.contains(KeyCode.W)) ny -= speed;
            if (pressedKeys.contains(KeyCode.S)) ny += speed;
            if (pressedKeys.contains(KeyCode.Q) || pressedKeys.contains(KeyCode.A)) nx -= speed;
            if (pressedKeys.contains(KeyCode.D)) nx += speed;
            model.setCursor(2, nx, ny);
        }
        if (numPlayers >= 4) {
            int nx = model.getPlayer(3).getCursorX(), ny = model.getPlayer(3).getCursorY();
            if (pressedKeys.contains(KeyCode.I)) ny -= speed;
            if (pressedKeys.contains(KeyCode.K)) ny += speed;
            if (pressedKeys.contains(KeyCode.J)) nx -= speed;
            if (pressedKeys.contains(KeyCode.L)) nx += speed;
            model.setCursor(3, nx, ny);
        }
        if (pressedKeys.contains(KeyCode.ESCAPE)) showMenu();
    }

    public static void main(String[] args) {
        launch(args);
    }
}