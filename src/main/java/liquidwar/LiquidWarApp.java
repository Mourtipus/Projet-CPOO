package liquidwar;

import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class LiquidWarApp extends Application {

    private int screenWidth;
    private int screenHeight;
    private Stage primaryStage;
    private StackPane root;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        
        Rectangle2D bounds = Screen.getPrimary().getBounds();
        this.screenWidth = (int) bounds.getWidth();
        this.screenHeight = (int) bounds.getHeight();

        this.root = new StackPane();
        Scene mainScene = new Scene(root, screenWidth, screenHeight);

        stage.setTitle("Liquid War");
        stage.setScene(mainScene);
        
        stage.setFullScreen(true);
        stage.setFullScreenExitHint(""); 

        showMenu();
        stage.show();
    }

    public void showMenu() {
        Menu menu = new Menu(this, screenWidth, screenHeight);
        root.getChildren().setAll(menu.getRoot());
    }

    public void startSoloGame() {
        GameModel model = new GameModel(screenWidth, screenHeight); 
        GameView gameView = new GameView(screenWidth, screenHeight);
        gameView.getCanvas().setOnMouseMoved(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        gameView.getCanvas().setOnMouseDragged(e -> model.setCursor(0, (int) e.getX(), (int) e.getY()));
        root.getChildren().setAll(gameView.getCanvas());
        new javafx.animation.AnimationTimer() {
            @Override
            public void handle(long now) {
                model.update();
                gameView.render(model.getCurrentState());
               
            }
        }.start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}