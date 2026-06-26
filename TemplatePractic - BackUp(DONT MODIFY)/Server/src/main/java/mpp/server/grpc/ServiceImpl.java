package mpp.server.grpc;

import io.grpc.stub.StreamObserver;
import mpp.network.ObserverManager;
import mpp.network.proto.Ack;
import mpp.network.proto.ActionRequest;
import mpp.network.proto.AppServiceGrpc;
import mpp.network.proto.LoginRequest;
import mpp.network.proto.ServerResponse;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * gRPC service implementation.
 * @GrpcService registers this bean with the gRPC server automatically.
 *
 * ObserverManager flow:
 *  1. Client calls subscribe() → StreamObserver registered under their username
 *  2. Client calls sendAction() → service processes it, then calls observerManager.broadcast()
 *  3. broadcast() pushes ServerResponse to ALL registered clients simultaneously
 *
 * Per-exam steps:
 *  1. Rename class (e.g. GameServiceImpl)
 *  2. Inject your exam service via constructor
 *  3. Fill in subscribe() — validate user, register observer, push initial state
 *  4. Fill in sendAction() switch — delegate to service, then broadcast result
 */
@GrpcService
public class ServiceImpl extends AppServiceGrpc.AppServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(ServiceImpl.class);

    // One ObserverManager instance shared across all RPCs — holds all connected clients
    // T = ServerResponse (the message type the server pushes to clients)
    private final ObserverManager<ServerResponse> observerManager = new ObserverManager<>();

    // TODO: inject your exam service via constructor, e.g.:
    // private final GameService gameService;
    // public ServiceImpl(GameService gameService) { this.gameService = gameService; }

    /**
     * CLIENT → SERVER: called once at login.
     * Keeps the stream open — server pushes ServerResponse updates via observerManager.broadcast().
     */
    @Override
    public void subscribe(LoginRequest request, StreamObserver<ServerResponse> responseObserver) {
        String username = request.getUsername();
        log.info("Client subscribing: {}", username);

        // TODO: validate username against your player repo, throw if not found:
        // playerRepo.findByUsername(username)
        //     .orElseThrow(() -> new RuntimeException("Unknown user: " + username));

        // Register the client's stream — now broadcast() will reach them
        observerManager.register(username, responseObserver);
        log.info("Registered observer for {}. Total connected: {}", username, observerManager.size());

        // Confirm login to the client
        responseObserver.onNext(ServerResponse.newBuilder()
                .setType("LOGIN_OK")
                .addPayload(username)
                .build());

        // TODO: push initial state if needed, e.g. when enough players are connected:
        // if (observerManager.size() == 3) {
        //     ServerResponse gameStart = gameService.buildGameStartResponse();
        //     observerManager.broadcast(gameStart);
        // }

        // Do NOT call onCompleted() — stream stays open for the entire session
    }

    /**
     * CLIENT → SERVER: called for every player action (submit positions, guess, etc.).
     * After processing, broadcast the updated state to ALL connected clients.
     */
    @Override
    public void sendAction(ActionRequest request, StreamObserver<Ack> responseObserver) {
        try {
            // TODO: replace switch cases per exam
            // switch (request.getType()) {
            //     case "SUBMIT_POSITIONS" -> {
            //         gameService.submitPositions(request.getParams(0), request.getParamsList());
            //         // broadcast only when ALL players submitted (gameService tracks this):
            //         if (gameService.allPositionsSubmitted()) {
            //             observerManager.broadcast(gameService.buildGameStartResponse());
            //         }
            //     }
            //     case "SUBMIT_GUESS" -> {
            //         gameService.submitGuess(request.getParams(0), request.getParams(1), ...);
            //         // broadcast only when ALL players guessed this round:
            //         if (gameService.allGuessesSubmitted()) {
            //             observerManager.broadcast(gameService.buildRoundResultResponse());
            //         }
            //     }
            //     default -> throw new IllegalArgumentException("Unknown action: " + request.getType());
            // }

            responseObserver.onNext(Ack.newBuilder().setSuccess(true).build());
        } catch (Exception e) {
            log.error("Error handling action {}: {}", request.getType(), e.getMessage());
            responseObserver.onNext(Ack.newBuilder()
                    .setSuccess(false)
                    .setMessage(e.getMessage())
                    .build());
        }
        responseObserver.onCompleted();
    }
}
