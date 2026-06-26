package mpp.server.grpc;

import io.grpc.stub.StreamObserver;
import mpp.network.ObserverManager;
import mpp.network.proto.Ack;
import mpp.network.proto.ActionRequest;
import mpp.network.proto.AppServiceGrpc;
import mpp.network.proto.LoginRequest;
import mpp.network.proto.ServerResponse;
import mpp.server.service.GameService;
import mpp.server.service.NPlayerGameService;
import mpp.server.service.RoleBasedGameService;
import mpp.server.service.SinglePlayerGameService;
import mpp.server.service.TwoPlayerGameService;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicReference;

/**
 * gRPC service implementation.
 *
 * ── HOW TO USE ────────────────────────────────────────────────────────────────
 *
 *  STEP 1 — Pick your game type and uncomment @Service in exactly ONE file:
 *    A) SinglePlayerGameService.java  — "un joc cu un jucator"
 *    B) NPlayerGameService.java       — N players submit simultaneously
 *    C) TwoPlayerGameService.java     — 2 players, turns alternate
 *    D) RoleBasedGameService.java     — jury / correctors / control points
 *
 *  STEP 2 — In subscribe(): uncomment the block for your type, delete the others.
 *
 *  STEP 3 — In sendAction(): uncomment the switch for your type, delete the others.
 *
 * ── CLASAMENT RULE (1p in every subject) ─────────────────────────────────────
 *  Always finish a game with:
 *    gameService.finalizeGame(username);
 *    observerManager.send(username, gameService.buildGameEndResponse(username));
 *    observerManager.broadcast(gameService.buildClassamentResponse());
 */
@GrpcService
public class ServiceImpl extends AppServiceGrpc.AppServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(ServiceImpl.class);

    /** Holds all connected clients. broadcast() → everyone; send(username) → one. */
    private final ObserverManager<ServerResponse> observerManager = new ObserverManager<>();

    /** Injected by Spring — whichever subclass has @Service uncommented. */
    private final GameService gameService;

    /** 2-player matchmaking (type C only) — uncomment field + usage in subscribe() */
    // private final AtomicReference<String> waitingPlayer = new AtomicReference<>();

    public ServiceImpl(GameService gameService) {
        this.gameService = gameService;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // subscribe() — called once per client at login, stream stays open
    // ═════════════════════════════════════════════════════════════════════════
    @Override
    public void subscribe(LoginRequest request, StreamObserver<ServerResponse> responseObserver) {
        String username = request.getUsername();
        log.info("Client subscribing: {}", username);

        // TODO: validate username against repo:
        // playerRepo.findByUsername(username)
        //     .orElseThrow(() -> new RuntimeException("Unknown user: " + username));

        observerManager.register(username, responseObserver);
        log.info("Registered {}. Total connected: {}", username, observerManager.size());

        // ── TYPE A: Single-player ─────────────────────────────────────────────
        // SinglePlayerGameService svc = (SinglePlayerGameService) gameService;
        // svc.startGame(username);
        // responseObserver.onNext(svc.buildGameStartResponse(username));
        // responseObserver.onNext(svc.buildClassamentResponse());

        // ── TYPE B: N-player simultaneous ─────────────────────────────────────
        // NPlayerGameService svc = (NPlayerGameService) gameService;
        // responseObserver.onNext(ServerResponse.newBuilder()
        //     .setType("LOGIN_OK").addPayload(username).build());
        // responseObserver.onNext(svc.buildClassamentResponse());
        // if (observerManager.size() == svc.playerCount) {
        //     svc.startMultiplayerGame(observerManager.getAllUsernames());
        //     observerManager.broadcast(svc.buildGameStartResponse());
        // }

        // ── TYPE C: 2-player matchmaking ──────────────────────────────────────
        // TwoPlayerGameService svc = (TwoPlayerGameService) gameService;
        // responseObserver.onNext(ServerResponse.newBuilder()
        //     .setType("LOGIN_OK").addPayload(username).build());
        // responseObserver.onNext(svc.buildClassamentResponse());
        // String opponent = waitingPlayer.getAndSet(null);
        // if (opponent != null && observerManager.contains(opponent)) {
        //     svc.createGame(opponent, username);
        //     observerManager.send(opponent, svc.buildGameStartResponse(opponent, username));
        //     observerManager.send(username,  svc.buildGameStartResponse(username, opponent));
        // } else {
        //     waitingPlayer.set(username);
        //     observerManager.send(username, ServerResponse.newBuilder().setType("WAITING").build());
        // }

        // ── TYPE D: Role-based ────────────────────────────────────────────────
        // RoleBasedGameService svc = (RoleBasedGameService) gameService;
        // responseObserver.onNext(svc.buildLoginResponse(username));

        // ── DEFAULT (remove once you pick a type above) ───────────────────────
        responseObserver.onNext(ServerResponse.newBuilder()
                .setType("LOGIN_OK").addPayload(username).build());

        // Do NOT call onCompleted() — stream stays open for the entire session
    }

    // ═════════════════════════════════════════════════════════════════════════
    // sendAction() — called for every player action during the game
    // params(0) = username, params(1..n) = action data
    // ═════════════════════════════════════════════════════════════════════════
    @Override
    public void sendAction(ActionRequest request, StreamObserver<Ack> responseObserver) {
        try {

            // ── TYPE A: Single-player ─────────────────────────────────────────
            // SinglePlayerGameService svc = (SinglePlayerGameService) gameService;
            // switch (request.getType()) {
            //     case "SUBMIT" -> {
            //         String username = request.getParams(0);
            //         svc.processSubmit(username, request.getParams(1));
            //         observerManager.send(username, svc.buildRoundResultResponse(username));
            //         if (svc.isGameFinished(username)) {
            //             svc.finalizeGame(username);
            //             observerManager.send(username, svc.buildGameEndResponse(username));
            //             observerManager.broadcast(svc.buildClassamentResponse()); // ← always!
            //         }
            //     }
            //     default -> throw new IllegalArgumentException("Unknown: " + request.getType());
            // }

            // ── TYPE B: N-player simultaneous ─────────────────────────────────
            // NPlayerGameService svc = (NPlayerGameService) gameService;
            // switch (request.getType()) {
            //     case "SUBMIT" -> {
            //         boolean allIn = svc.recordSubmission(request.getParams(0), request.getParams(1));
            //         if (allIn) {
            //             svc.processRound();
            //             observerManager.broadcast(svc.buildRoundResultResponse());
            //             svc.resetRound();
            //             if (svc.isLastRound()) {
            //                 observerManager.broadcast(svc.buildClassamentResponse()); // ← always!
            //             }
            //         }
            //     }
            //     default -> throw new IllegalArgumentException("Unknown: " + request.getType());
            // }

            // ── TYPE C: 2-player turn-based ───────────────────────────────────
            // TwoPlayerGameService svc = (TwoPlayerGameService) gameService;
            // switch (request.getType()) {
            //     case "MAKE_MOVE" -> {
            //         TwoPlayerGameService.MoveResult result =
            //             svc.processMove(request.getParams(0), request.getParams(1));
            //         observerManager.send(result.getMover(),    svc.buildBoardUpdate(result, result.getMover()));
            //         observerManager.send(result.getOpponent(), svc.buildBoardUpdate(result, result.getOpponent()));
            //         if (result.isGameOver()) {
            //             svc.finalizeGame(result.getMover());
            //             observerManager.broadcast(svc.buildClassamentResponse()); // ← always!
            //         }
            //     }
            //     default -> throw new IllegalArgumentException("Unknown: " + request.getType());
            // }

            // ── TYPE D: Role-based ────────────────────────────────────────────
            // RoleBasedGameService svc = (RoleBasedGameService) gameService;
            // switch (request.getType()) {
            //     case "ADD_SCORE" -> {
            //         String member      = request.getParams(0);
            //         String participant = request.getParams(1);
            //         int    score       = Integer.parseInt(request.getParams(2));
            //         boolean duplicate  = /* TODO: check if member already scored */ false;
            //         if (duplicate) {
            //             observerManager.send(member, svc.buildDuplicateScoreError(participant));
            //         } else {
            //             svc.addScore(member, participant, score);
            //             observerManager.broadcast(svc.buildParticipantUpdate(participant));
            //         }
            //     }
            //     default -> throw new IllegalArgumentException("Unknown: " + request.getType());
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
