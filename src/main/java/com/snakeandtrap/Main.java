package com.snakeandtrap;

import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.ui.SceneManager;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameLogger;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Main JavaFX Application entrypoint for SNAKE & TRAP.
 */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        GameLogger.info("APP", "Launching " + Constants.GAME_TITLE + " v" + Constants.GAME_VERSION);
        SceneManager.getInstance().initialize(primaryStage);
        SceneManager.getInstance().showMainMenu();
    }

    @Override
    public void stop() {
        GameLogger.info("APP", "Shutting down SNAKE & TRAP...");
        ConnectionManager.getInstance().shutdownAll();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
