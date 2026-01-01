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

/**
 * Launcher gérant la navigation, la fenêtre plein écran adaptative
 * et le mode multijoueur local (jusqu'à 4 joueurs).
 */
public class LiquidWarApp extends Application {
    
    // Taille LOGIQUE fixe du jeu (indépendante de la résolution d'écran)
    public static final int LOGIC_WIDTH = 1400;
    public static final int LOGIC_HEIGHT = 700;

    private int windowWidth;
    private int windowHeight;
    private StackPane rootContainer;
    private Scene mainScene;

    // Gestionnaire de touches pour permettre des mouvements simultanés et fluides
    private final Set<KeyCode> pressedKeys = new HashSet<>();

    @Override
    public void start(Stage stage) {
        // 1. Détection de l'espace de travail disponible (évite la barre des tâches)
        Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
        this.windowWidth = (int) visualBounds.getWidth();
        this.windowHeight = (int) visualBounds.getHeight();

        // 2. Initialisation du conteneur racine
        this.rootContainer = new StackPane();
        this.mainScene = new Scene(rootContainer, windowWidth, windowHeight);

        // 3. Configuration des écouteurs de touches globaux
        mainScene.setOnKeyPressed(e -> pressedKeys.add(e.getCode()));
        mainScene.setOnKeyReleased(e -> pressedKeys.remove(e.getCode()));

        // 4. Configuration de la fenêtre en "Fenêtre Plein Écran"
        stage.setTitle("Liquid War - L3 Project");
        stage.setScene(mainScene);
        stage.setMaximized(true); 
        stage.setResizable(true); 

        showMenu();
        stage.show();
    }

    /**
     * Affiche le menu principal.
     */
    public void showMenu() {
        Menu menu = new Menu(this, windowWidth, windowHeight);
        rootContainer.getChildren().setAll(menu.getRoot());
    }

    /**
     * Lance le mode Solo (1 Humain vs 1 Bot).
     */
    public void startSoloGame() {
        runGame(4); // Initialise le modèle pour 2 entités
    }

    /**
     * Lance le mode Multijoueur Local (4 Humains).
     */
    public void startLocalMultiplayer() {
        runGame(4); // Initialise le modèle pour 4 entités
    }

    /**
     * Méthode générique de lancement de session.
     */
    private void runGame(int numPlayers) {
        // Création du modèle avec la taille logique et le nombre de joueurs
        GameModel model = new GameModel(LOGIC_WIDTH, LOGIC_HEIGHT, numPlayers);
        GameView gameView = new GameView(model);
        Canvas canvas = gameView.getCanvas();

        // SCALING : On étire visuellement le jeu pour remplir la fenêtre actuelle
        double scaleX = (double) windowWidth / LOGIC_WIDTH;
        double scaleY = (double) windowHeight / LOGIC_HEIGHT;
        canvas.setScaleX(scaleX);
        canvas.setScaleY(scaleY);

        rootContainer.getChildren().setAll(canvas);

        // Configuration de la souris pour le Joueur 1 (Index 0)
        // JavaFX gère la conversion des coordonnées locales automatiquement via setScale
        canvas.setOnMouseMoved(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        canvas.setOnMouseDragged(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));

        // Boucle de jeu
        new AnimationTimer() {
            private long lastTime = 0;

            @Override
            public void handle(long now) {
                if (lastTime == 0) { lastTime = now; return; }
                
                // Si on a quitté la session
                if (!rootContainer.getChildren().contains(canvas)) {
                    this.stop();
                    return;
                }

                double elapsedSeconds = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;
                double fps = 1.0 / elapsedSeconds;

                // 1. Mise à jour des joueurs au clavier (2, 3 et 4)
                updateKeyboardPlayers(model, numPlayers);

                // 2. Mise à jour de la logique physique
                model.update();

                // 3. Rendu graphique
                gameView.render(fps);
            }
        }.start();
    }

    /**
     * Gère les déplacements clavier pour les joueurs supplémentaires.
     */
    private void updateKeyboardPlayers(GameModel model, int numPlayers) {
        int speed = 6; // Vitesse de déplacement des curseurs au clavier

        // Joueur 2 : Flèches Directionnelles
        if (numPlayers >= 2) {
            int nx = model.getPlayer(1).getCursorX();
            int ny = model.getPlayer(1).getCursorY();
            if (pressedKeys.contains(KeyCode.UP)) ny -= speed;
            if (pressedKeys.contains(KeyCode.DOWN)) ny += speed;
            if (pressedKeys.contains(KeyCode.LEFT)) nx -= speed;
            if (pressedKeys.contains(KeyCode.RIGHT)) nx += speed;
            model.setCursor(1, nx, ny);
        }

        // Joueur 3 : ZQSD (gère aussi WASD pour compatibilité)
        if (numPlayers >= 3) {
            int nx = model.getPlayer(2).getCursorX();
            int ny = model.getPlayer(2).getCursorY();
            if (pressedKeys.contains(KeyCode.Z) || pressedKeys.contains(KeyCode.W)) ny -= speed;
            if (pressedKeys.contains(KeyCode.S)) ny += speed;
            if (pressedKeys.contains(KeyCode.Q) || pressedKeys.contains(KeyCode.A)) nx -= speed;
            if (pressedKeys.contains(KeyCode.D)) nx += speed;
            model.setCursor(2, nx, ny);
        }

        // Joueur 4 : IJKL
        if (numPlayers >= 4) {
            int nx = model.getPlayer(3).getCursorX();
            int ny = model.getPlayer(3).getCursorY();
            if (pressedKeys.contains(KeyCode.I)) ny -= speed;
            if (pressedKeys.contains(KeyCode.K)) ny += speed;
            if (pressedKeys.contains(KeyCode.J)) nx -= speed;
            if (pressedKeys.contains(KeyCode.L)) nx += speed;
            model.setCursor(3, nx, ny);
        }

        // Raccourcis globaux en jeu
        if (pressedKeys.contains(KeyCode.ESCAPE)) {
            showMenu();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}