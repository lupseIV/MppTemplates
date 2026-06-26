package mpp.server.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: 2-PLAYER TURN-BASED (WebSocket / STOMP version)
 * Subject clue: "doi jucatori", "jucatorul (cand ii vine randul)", "ghiceste pozitia"
 * Examples: Barcute, Avioane, X-O, etc.
 *
 * Flow (in WebSocketController.handleAction):
 *  JOIN      → matchmaking (waitingPlayer AtomicReference in controller)
 *            → if paired: createGame() → sendToUser(p1, "notify", buildGameStart(p1,p2))
 *                                      → sendToUser(p2, "notify", buildGameStart(p2,p1))
 *  MAKE_MOVE → processMove() → sendToUser(p1, "notify", buildBoardUpdate(result, p1))
 *                             → sendToUser(p2, "notify", buildBoardUpdate(result, p2))
 *            → if game over: broadcast("clasament", buildClassament())
 *
 * NOTE: use sendToUser() for game events, broadcast() only for clasament.
 *
 * TO ACTIVATE: uncomment @Service below (only ONE subclass should have @Service active)
 */
// @Service
public class TwoPlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo gameRepo;
    //
    // public TwoPlayerGameService(SimpMessagingTemplate messaging, GameRepo gameRepo) {
    //     super(messaging);
    //     this.gameRepo = gameRepo;
    // }

    public TwoPlayerGameService(SimpMessagingTemplate messaging) {
        super(messaging);
    }

    // ── In-memory state ───────────────────────────────────────────────────────
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();
    private final Map<String, String> opponents = new ConcurrentHashMap<>();
    private final Map<String, String> currentTurn = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    public void createGame(String player1, String player2) {
        log.info("Creating 2-player game: {} vs {}", player1, player2);
        scores.put(player1, 0);
        scores.put(player2, 0);
        opponents.put(player1, player2);
        opponents.put(player2, player1);
        currentTurn.put(player1, player1); // player1 goes first
        currentTurn.put(player2, player1);
        // TODO: save Game entity
    }

    public String getOpponent(String username) {
        return opponents.get(username);
    }

    public boolean isMyTurn(String username) {
        return username.equals(currentTurn.get(username));
    }

    public void switchTurn(String username) {
        String next = opponents.get(username);
        currentTurn.put(username, next);
        currentTurn.put(next, next);
    }

    /**
     * Processes a move and returns a MoveResult.
     */
    public MoveResult processMove(String mover, String position) {
        log.info("Move from {}: {}", mover, position);
        String opponent = opponents.get(mover);

        // TODO: apply move, check hit, update score:
        // boolean hit = checkHit(mover, opponent, position);
        // if (hit) scores.merge(mover, points, Integer::sum);
        // boolean gameOver = checkWin(mover);
        boolean gameOver = false;

        if (!gameOver) switchTurn(mover);

        return new MoveResult(mover, opponent, "TODO:board-" + mover, "TODO:board-" + opponent, gameOver);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    public Map<String, Object> buildGameStart(String forPlayer, String opponent) {
        return Map.of(
                "type", "GAME_START",
                "opponent", opponent
                // TODO: add player's own config, board, piece position
        );
    }

    public Map<String, Object> buildBoardUpdate(MoveResult result, String forPlayer) {
        boolean myTurn = !forPlayer.equals(result.mover());
        String board = forPlayer.equals(result.mover())
                ? result.boardForMover() : result.boardForOpponent();
        return Map.of(
                "type", "BOARD_UPDATE",
                "board", board,
                "turn", myTurn ? "YOUR_TURN" : "WAIT",
                "gameOver", result.gameOver()
                // TODO: add hit/miss, score delta
        );
    }

    // ════════════════════════════════════════════════════════════════════════
    // MoveResult record
    // ════════════════════════════════════════════════════════════════════════

    public record MoveResult(String mover, String opponent,
                             String boardForMover, String boardForOpponent,
                             boolean gameOver) {}

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
