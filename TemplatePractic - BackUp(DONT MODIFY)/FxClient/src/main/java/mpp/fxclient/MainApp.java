package mpp.fxclient;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.function.Consumer;

/**
 * JavaFX entry point and scene manager.
 *
 * HOW TO USE:
 *
 * Switch to a new scene (exam controller wired from FXML):
 *   MainApp.switchScene("login.fxml", "Login");
 *
 * Switch and pass data to the controller before showing:
 *   MainApp.switchScene("game.fxml", "Game", (GameController c) -> c.init(username));
 *
 * Push UI update from a gRPC stream callback:
 *   MainApp.runOnUI(() -> scoreLabel.setText("Score: " + score));
 *
 * FXMLs go in: src/main/resources/mpp/fxclient/views/
 */
public class MainApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(MainApp.class);

    // Views directory — all FXMLs live here
    private static final String VIEWS_PATH = "/mpp/fxclient/views/";

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        primaryStage.setOnCloseRequest(e -> {
            GrpcClientConnection.getInstance().disconnect();
            Platform.exit();
        });
        // TODO: connect to gRPC server and switch to login scene, e.g.:
        // GrpcClientConnection.getInstance().connect("localhost", 6565);
        // switchScene("login.fxml", "Login");
    }

    /**
     * Switch to a different FXML scene.
     * Safe to call from any thread — delegates to JavaFX thread if needed.
     */
    public static void switchScene(String fxml, String title) {
        runOnUI(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(
                        MainApp.class.getResource(VIEWS_PATH + fxml));
                Scene scene = new Scene(loader.load());
                primaryStage.setScene(scene);
                primaryStage.setTitle(title);
                primaryStage.show();
            } catch (IOException e) {
                log.error("Failed to load FXML: {}", fxml, e);
            }
        });
    }

    /**
     * Switch scene and configure the controller before showing.
     * Use this to pass data (e.g. username, game state) into the next screen.
     *
     * Example:
     *   MainApp.switchScene("game.fxml", "Game", (GameController c) -> c.init(username));
     */
    public static <C> void switchScene(String fxml, String title, Consumer<C> controllerConfig) {
        runOnUI(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(
                        MainApp.class.getResource(VIEWS_PATH + fxml));
                Scene scene = new Scene(loader.load());
                C controller = loader.getController();
                controllerConfig.accept(controller);
                primaryStage.setScene(scene);
                primaryStage.setTitle(title);
                primaryStage.show();
            } catch (IOException e) {
                log.error("Failed to load FXML: {}", fxml, e);
            }
        });
    }

    /** Returns the primary stage. Use for setting window size or title directly. */
    public static Stage getStage() {
        return primaryStage;
    }

    /**
     * Run a task on the JavaFX UI thread.
     * ALWAYS use this when updating UI from a gRPC StreamObserver callback —
     * gRPC callbacks run on a non-UI thread and JavaFX will throw if you update controls directly.
     */
    public static void runOnUI(Runnable task) {
        if (Platform.isFxApplicationThread()) {
            task.run();
        } else {
            Platform.runLater(task);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
