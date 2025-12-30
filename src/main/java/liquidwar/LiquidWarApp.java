package liquidwar;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.input.KeyCode;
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
            
            StackPane root = new StackPane(view.getCanvas());
            Scene scene = new Scene(root, WIDTH, HEIGHT);
            
            setupInputHandling(scene);
            
            stage.setTitle("Liquid War - L3 (Multithreaded)");
            stage.setScene(scene);
            stage.setResizable(false);
            stage.show();
            
            startGameLoop();
        }

        private void setupInputHandling(Scene scene) {
            // Souris
            view.getCanvas().setOnMouseMoved(e -> model.setCursor((int)e.getX(), (int)e.getY()));
            view.getCanvas().setOnMouseDragged(e -> model.setCursor((int)e.getX(), (int)e.getY()));
            
            // Clavier (T-015 : Debug)
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.D) {
                    view.toggleDebug();
                }
            });
        }

        private void startGameLoop() {
            new AnimationTimer() {
                // Variables pour le calcul des FPS
                long lastTime = 0;
                
                @Override
                public void handle(long now) {
                    if (lastTime == 0) {
                        lastTime = now;
                        return;
                    }
                    
                    // Calcul du Delta Time en secondes
                    double elapsedSeconds = (now - lastTime) / 1_000_000_000.0;
                    lastTime = now;
                    
                    // Calcul FPS instantané
                    double fps = 1.0 / elapsedSeconds;

                    model.update();
                    view.render(fps); // On passe les FPS à la vue
                }
            }.start();
        }
    }
}