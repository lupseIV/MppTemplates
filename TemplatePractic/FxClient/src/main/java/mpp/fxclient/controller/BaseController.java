package mpp.fxclient.controller;

import javafx.scene.control.Alert;
import mpp.fxclient.GrpcClientConnection;
import mpp.fxclient.MainApp;
import mpp.network.proto.AppServiceGrpc;

/**
 * Abstract base for all exam controllers.
 * Extend this in every FXML controller you create during the exam.
 *
 * HOW TO USE:
 *
 *   public class LoginController extends BaseController {
 *
 *       @FXML private TextField usernameField;
 *
 *       @FXML
 *       void onLogin() {
 *           String username = usernameField.getText().trim();
 *           LoginRequest req = LoginRequest.newBuilder().setUsername(username).build();
 *
 *           getStub().subscribe(req, new StreamObserver<ServerResponse>() {
 *               @Override
 *               public void onNext(ServerResponse response) {
 *                   // ALWAYS wrap UI updates in runOnUI()
 *                   runOnUI(() -> handleServerUpdate(response));
 *               }
 *               @Override public void onError(Throwable t) { showError(t.getMessage()); }
 *               @Override public void onCompleted() {}
 *           });
 *       }
 *   }
 */
public abstract class BaseController {

    /**
     * Returns the async gRPC stub — use this to make all RPC calls.
     * The stub is the same shared instance across all controllers.
     */
    protected AppServiceGrpc.AppServiceStub getStub() {
        return GrpcClientConnection.getInstance().getStub();
    }

    /**
     * Run a task on the JavaFX UI thread.
     * REQUIRED when updating any UI control from a gRPC StreamObserver callback.
     *
     * Example:
     *   runOnUI(() -> statusLabel.setText("Game started!"));
     */
    protected void runOnUI(Runnable task) {
        MainApp.runOnUI(task);
    }

    /**
     * Show a modal error dialog.
     * Safe to call from any thread.
     */
    protected void showError(String message) {
        runOnUI(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }

    /**
     * Show a modal info dialog.
     * Safe to call from any thread.
     */
    protected void showInfo(String message) {
        runOnUI(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Info");
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }
}
