package mpp.fxclient.controller;

import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reusable gRPC StreamObserver template for server-push updates.
 * Handles onError and onCompleted boilerplate and guarantees all
 * UI updates run on the JavaFX thread.
 *
 * HOW TO USE — inline in your controller's login/subscribe call:
 *
 *   getStub().subscribe(request, new BaseStreamObserver<ServerResponse>(this) {
 *       @Override
 *       protected void handleResponse(ServerResponse response) {
 *           switch (response.getType()) {
 *               case "GAME_START"    -> MainApp.switchScene("game.fxml", "Game");
 *               case "ROUND_RESULT"  -> updateBoard(response.getPayloadList());
 *               case "FINAL_RANKING" -> showRanking(response.getPayloadList());
 *               default -> log.warn("Unknown response type: {}", response.getType());
 *           }
 *       }
 *   });
 *
 * handleResponse() is already on the JavaFX thread — update UI directly, no runOnUI() needed.
 *
 * @param <T> the protobuf message type pushed by the server (e.g. ServerResponse)
 */
public abstract class BaseStreamObserver<T> implements StreamObserver<T> {

    protected final Logger log = LoggerFactory.getLogger(getClass());
    private final BaseController controller;

    protected BaseStreamObserver(BaseController controller) {
        this.controller = controller;
    }

    /**
     * Called on the JavaFX thread whenever the server pushes a message.
     * Switch on the message type and update UI directly.
     */
    protected abstract void handleResponse(T response);

    @Override
    public final void onNext(T response) {
        // Dispatch to JavaFX thread before calling handleResponse
        controller.runOnUI(() -> handleResponse(response));
    }

    @Override
    public void onError(Throwable t) {
        log.error("gRPC stream error", t);
        controller.showError("Connection error: " + t.getMessage());
    }

    @Override
    public void onCompleted() {
        // Server closed the stream — override if you need to react (e.g. re-enable login button)
        log.info("gRPC stream completed");
    }
}
