package liquidwar;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class LiquidWarApp {
    
    public static void main(String[] args) {
        Application.launch(LiquidWarLogic.class, args);
    }

    public static class LiquidWarLogic extends Application {

        private static final int WIDTH = 1400;
        private static final int HEIGHT = 700;

        private GameModel model;
        private GameView view;

        @Override
        public void start(Stage stage) {
            model = new GameModel(WIDTH, HEIGHT);
            view = new GameView(model);
            setupInputHandling();
            StackPane root = new StackPane(view.getCanvas());
            Scene scene = new Scene(root, WIDTH, HEIGHT);
            
            stage.setTitle("Liquid War- L3");
            stage.setScene(scene);
            stage.setResizable(false);
            stage.show();
            startGameLoop();
        }

        private void setupInputHandling() {
            view.getCanvas().setOnMouseMoved(e -> model.setCursor((int)e.getX(), (int)e.getY()));
            
            view.getCanvas().setOnMouseDragged(e -> {
                model.setCursor((int)e.getX(), (int)e.getY());
             
            });
        }

        private void startGameLoop() {
            new AnimationTimer() {
                @Override
                public void handle(long now) {
                    model.update();
                    view.render();
                }
            }.start();
        }
    }
}