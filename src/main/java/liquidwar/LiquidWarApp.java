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
    
    // Taille logique du jeu
    public static final int LOGIC_WIDTH = 1400;
    public static final int LOGIC_HEIGHT = 700;

    private int windowWidth;
    private int windowHeight;
    private StackPane rootContainer;
    private Scene mainScene;
    private AnimationTimer gameLoop; // Important pour pouvoir arrêter le jeu

    private final Set<KeyCode> pressedKeys = new HashSet<>();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        this.windowWidth = (int) visualBounds.getWidth();
        this.windowHeight = (int) visualBounds.getHeight();

        this.rootContainer = new StackPane();
        this.mainScene = new Scene(rootContainer, windowWidth, windowHeight);

        // Écouteurs globaux
        mainScene.setOnKeyPressed(e -> pressedKeys.add(e.getCode()));
        mainScene.setOnKeyReleased(e -> pressedKeys.remove(e.getCode()));

        stage.setTitle("Liquid War - L3 Project");
        stage.setScene(mainScene);
        stage.setMaximized(true); 
        stage.setResizable(true); 

        showMenu();
        stage.show();
    }

    public void showMenu() {
        if (gameLoop != null) { 
            gameLoop.stop(); 
            gameLoop = null; 
        }
        Menu menu = new Menu(this, windowWidth, windowHeight);
        rootContainer.getChildren().setAll(menu.getRoot());
    }

    
    
    public void startGame(String mapName, int numPlayers) {
        runGame(mapName, numPlayers);
    }


    public void showMapSelection(int numPlayers) {
    MapMenu mapMenu = new MapMenu(this, windowWidth, windowHeight, numPlayers);
    rootContainer.getChildren().setAll(mapMenu.getRoot());
}


    // --- MOTEUR DE JEU ---

    private void runGame(String mapName, int numPlayers) {
        // Création du modèle avec le nom de la map !
        GameModel model = new GameModel(LOGIC_WIDTH, LOGIC_HEIGHT, mapName, numPlayers);
        GameView view = new GameView(model);
        Canvas canvas = view.getCanvas();

        // Scaling pour adapter le jeu 1400x700 à l'écran du joueur
        double scaleX = (double) windowWidth / LOGIC_WIDTH;
        double scaleY = (double) windowHeight / LOGIC_HEIGHT;
        canvas.setScaleX(scaleX);
        canvas.setScaleY(scaleY);

        rootContainer.getChildren().setAll(canvas);

        // Souris (Joueur 0)
        canvas.setOnMouseMoved(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        canvas.setOnMouseDragged(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        
        // Raccourcis en jeu
        mainScene.setOnKeyPressed(e -> {
            pressedKeys.add(e.getCode());
            if (e.getCode() == KeyCode.D) view.toggleDebug();
            if (e.getCode() == KeyCode.ESCAPE) showMenu();
        });

        // Boucle de jeu
        gameLoop = new AnimationTimer() {
            long lastTime = 0;

            @Override
            public void handle(long now) {
                if (lastTime == 0) { lastTime = now; return; }
                
                // Si on a quitté la vue (retour menu), on arrête
                if (!rootContainer.getChildren().contains(canvas)) {
                    this.stop();
                    return;
                }

                double elapsedSeconds = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;
                double fps = 1.0 / elapsedSeconds;

                updateKeyboardPlayers(model, numPlayers);
                model.update();
                view.render(fps);
            }
        };
        gameLoop.start();
    }

    private void updateKeyboardPlayers(GameModel model, int numPlayers) {
        int speed = 10; 

        // Joueur 1 (Vert) : Flèches
        if (numPlayers > 1) { 
            // Si on est en Multi (4j) OU si on touche aux flèches en Solo (override bot)
            if (numPlayers > 2 || (numPlayers == 2 && (pressedKeys.contains(KeyCode.UP) || pressedKeys.contains(KeyCode.LEFT)))) {
                int nx = model.getPlayer(1).getCursorX();
                int ny = model.getPlayer(1).getCursorY();
                if (pressedKeys.contains(KeyCode.UP)) ny -= speed;
                if (pressedKeys.contains(KeyCode.DOWN)) ny += speed;
                if (pressedKeys.contains(KeyCode.LEFT)) nx -= speed;
                if (pressedKeys.contains(KeyCode.RIGHT)) nx += speed;
                model.setCursor(1, nx, ny);
            }
        }

        // Joueur 2 (Bleu) : ZQSD
        if (numPlayers > 2) {
            int nx = model.getPlayer(2).getCursorX();
            int ny = model.getPlayer(2).getCursorY();
            if (pressedKeys.contains(KeyCode.Z) || pressedKeys.contains(KeyCode.W)) ny -= speed;
            if (pressedKeys.contains(KeyCode.S)) ny += speed;
            if (pressedKeys.contains(KeyCode.Q) || pressedKeys.contains(KeyCode.A)) nx -= speed;
            if (pressedKeys.contains(KeyCode.D)) nx += speed;
            model.setCursor(2, nx, ny);
        }

        // Joueur 3 (Jaune) : IJKL
        if (numPlayers > 3) {
            int nx = model.getPlayer(3).getCursorX();
            int ny = model.getPlayer(3).getCursorY();
            if (pressedKeys.contains(KeyCode.I)) ny -= speed;
            if (pressedKeys.contains(KeyCode.K)) ny += speed;
            if (pressedKeys.contains(KeyCode.J)) nx -= speed;
            if (pressedKeys.contains(KeyCode.L)) nx += speed;
            model.setCursor(3, nx, ny);
        }
    }
}