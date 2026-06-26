package mpp.fxclient.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import mpp.fxclient.MainApp;
import mpp.network.proto.LoginRequest;
import mpp.network.proto.ServerResponse;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Login screen controller.
 * On LOGIN_OK the stream observer is handed off to GameController via the AtomicReference.
 */
public class LoginController extends BaseController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label statusLabel;

    private String username;

    /**
     * Shared response handler — updated to point to GameController after scene switch.
     * All subsequent server-push messages are routed through this reference.
     */
    private final AtomicReference<Consumer<ServerResponse>> responseHandler =
            new AtomicReference<>(this::handleLoginResponse);

    @FXML
    public void onLogin() {
        username = usernameField.getText().trim();
        String password = passwordField.getText().trim();

        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Username and password required.");
            return;
        }

        statusLabel.setText("Connecting…");

        LoginRequest req = LoginRequest.newBuilder()
                .setUsername(username)
                .setPassword(password)
                .build();

        getStub().subscribe(req, new BaseStreamObserver<>(this) {
            @Override
            protected void handleResponse(ServerResponse response) {
                // Delegate to whichever controller is currently active
                responseHandler.get().accept(response);
            }
        });
    }

    private void handleLoginResponse(ServerResponse response) {
        if (response.getError()) {
            statusLabel.setText("Error: " + response.getErrorMessage());
            return;
        }
        switch (response.getType()) {
            case "LOGIN_OK" -> {
                // Switch to game window and hand off the response handler
                String loggedIn = response.getPayload(0);
                MainApp.switchScene("game.fxml", "Avioane — Game",
                        (GameController c) -> {
                            c.init(loggedIn, responseHandler);
                        });
            }
            default -> statusLabel.setText("Unexpected: " + response.getType());
        }
    }
}
