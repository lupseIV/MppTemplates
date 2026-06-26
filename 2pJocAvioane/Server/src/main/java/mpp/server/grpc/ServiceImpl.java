package mpp.server.grpc;

import io.grpc.stub.StreamObserver;
import mpp.network.ObserverManager;
import mpp.network.proto.Ack;
import mpp.network.proto.ActionRequest;
import mpp.network.proto.AppServiceGrpc;
import mpp.network.proto.LoginRequest;
import mpp.network.proto.ServerResponse;
import mpp.repository.impl.PlayerHibernateRepo;
import mpp.server.service.GameService;
import mpp.server.service.TwoPlayerGameService;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

@GrpcService
public class ServiceImpl extends AppServiceGrpc.AppServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(ServiceImpl.class);

    private final ObserverManager<ServerResponse> observerManager = new ObserverManager<>();
    private final TwoPlayerGameService gameService;
    private final PlayerHibernateRepo playerRepo;
    private final PasswordEncoder passwordEncoder;

    public ServiceImpl(GameService gameService,
                       PlayerHibernateRepo playerRepo,
                       PasswordEncoder passwordEncoder) {
        this.gameService = (TwoPlayerGameService) gameService;
        this.playerRepo = playerRepo;
        this.passwordEncoder = passwordEncoder;
    }

    // ════════════════════════════════════════════════════════════════════════
    // subscribe() — called once per login; stream stays open for entire session
    // ════════════════════════════════════════════════════════════════════════
    @Override
    public void subscribe(LoginRequest request, StreamObserver<ServerResponse> responseObserver) {
        String username = request.getUsername();
        String password = request.getPassword();
        log.info("Login attempt: {}", username);

        // Validate credentials
        var playerOpt = playerRepo.findByUsername(username);
        if (playerOpt.isEmpty()) {
            responseObserver.onNext(ServerResponse.newBuilder()
                    .setError(true)
                    .setErrorMessage("Unknown user: " + username)
                    .build());
            responseObserver.onCompleted();
            return;
        }
        if (!passwordEncoder.matches(password, playerOpt.get().getPassword())) {
            responseObserver.onNext(ServerResponse.newBuilder()
                    .setError(true)
                    .setErrorMessage("Invalid password")
                    .build());
            responseObserver.onCompleted();
            return;
        }

        observerManager.register(username, responseObserver);
        log.info("Registered {} — {} connected", username, observerManager.size());

        // Send LOGIN_OK → client opens game window
        responseObserver.onNext(ServerResponse.newBuilder()
                .setType("LOGIN_OK")
                .addPayload(username)
                .build());

        // Do NOT call onCompleted() — stream stays open
    }

    // ════════════════════════════════════════════════════════════════════════
    // sendAction() — player actions during the game
    // ════════════════════════════════════════════════════════════════════════
    @Override
    public void sendAction(ActionRequest request, StreamObserver<Ack> responseObserver) {
        try {
            switch (request.getType()) {

                // ── Player clicks "Start" after entering airplane position ──────────
                case "SET_POSITION" -> {
                    String username = request.getParams(0);
                    int row = Integer.parseInt(request.getParams(1));
                    int col = Integer.parseInt(request.getParams(2));
                    log.info("{} set position ({},{})", username, row, col);

                    String opponent = gameService.trySetPositionAndMatch(username, row, col);
                    if (opponent != null) {
                        // Game created — inform both players
                        observerManager.send(opponent, gameService.buildGameStartResponse(opponent, username));
                        observerManager.send(username, gameService.buildGameStartResponse(username, opponent));
                        log.info("Game started: {} vs {}", opponent, username);
                    } else {
                        observerManager.send(username, ServerResponse.newBuilder()
                                .setType("WAITING")
                                .build());
                    }
                }

                // ── Player guesses a position on opponent's board ────────────────────
                case "GUESS" -> {
                    String username = request.getParams(0);
                    int row = Integer.parseInt(request.getParams(1));
                    int col = Integer.parseInt(request.getParams(2));
                    log.info("{} guesses ({},{})", username, row, col);

                    if (!gameService.isMyTurn(username)) {
                        observerManager.send(username, ServerResponse.newBuilder()
                                .setError(true)
                                .setErrorMessage("Not your turn!")
                                .build());
                        break;
                    }

                    TwoPlayerGameService.GuessResult result = gameService.processGuess(username, row, col);
                    ServerResponse guessResponse = gameService.buildGuessResult(result);

                    observerManager.send(username, guessResponse);
                    observerManager.send(result.opponent(), guessResponse);

                    if (result.hit()) {
                        ServerResponse gameEnd = gameService.buildGameEndResponse(username);
                        observerManager.send(username, gameEnd);
                        observerManager.send(result.opponent(), gameEnd);
                        gameService.finalizeAvioane(username, result.opponent());
                    }
                }

                default -> throw new IllegalArgumentException("Unknown action: " + request.getType());
            }

            responseObserver.onNext(Ack.newBuilder().setSuccess(true).build());
        } catch (Exception e) {
            log.error("Error handling action {}: {}", request.getType(), e.getMessage(), e);
            responseObserver.onNext(Ack.newBuilder()
                    .setSuccess(false)
                    .setMessage(e.getMessage())
                    .build());
        }
        responseObserver.onCompleted();
    }
}
