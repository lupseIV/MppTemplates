package mpp.server.service;

import mpp.network.proto.ServerResponse;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: 2-PLAYER TURN-BASED
 * Subject clue: "doi jucatori", "jucatorul (cand ii vine randul)", "ghiceste pozitia"
 * Examples: Barcute (ships), Avioane (planes), X-O vs computer, Barca (1 player guesses other's boat)
 *
 * Flow:
 *  subscribe()  → register → matchmaking (AtomicReference<String> waitingPlayer in ServiceImpl)
 *                          → if paired: createGame() → send GAME_START to each player separately
 *  sendAction() → processMove() → send board update to BOTH players
 *               → if game over: finalizeGame() → broadcast CLASAMENT
 *
 * NOTE: use observerManager.send(username, response) — NOT broadcast() — for game events.
 *       Only use broadcast() for CLASAMENT_UPDATE.
 *
 * TO ACTIVATE: uncomment @Service below (and make sure no other subclass has @Service active)
 */
// @Service
public class TwoPlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo gameRepo;
    //
    // public TwoPlayerGameService(GameRepo gameRepo) {
    //     this.gameRepo = gameRepo;
    // }

    // ── In-memory state ───────────────────────────────────────────────────────
    /** username → score */
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();

    /** username → opponent username (set when game is created) */
    private final Map<String, String> opponents = new ConcurrentHashMap<>();

    /** username → whose turn it currently is for their game */
    private final Map<String, String> currentTurn = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Called from ServiceImpl.subscribe() when two players are matched.
     * Saves the pairing and initialises state. player1 goes first.
     *
     * @param player1 the player who was waiting
     * @param player2 the player who just connected
     */
    public void createGame(String player1, String player2) {
        log.info("Creating 2-player game: {} vs {}", player1, player2);
        scores.put(player1, 0);
        scores.put(player2, 0);
        opponents.put(player1, player2);
        opponents.put(player2, player1);
        currentTurn.put(player1, player1); // player1 goes first — use either key to look up
        currentTurn.put(player2, player1);
        // TODO: save Game entity with both players, startTime=now()
        // Game game = new Game();
        // game.setPlayer1(player1);
        // game.setPlayer2(player2);
        // game.setStartTime(LocalDateTime.now());
        // gameRepo.save(game);
    }

    /**
     * Returns the opponent's username for a given player.
     */
    public String getOpponent(String username) {
        return opponents.get(username);
    }

    /**
     * Returns true if it is this player's turn.
     */
    public boolean isMyTurn(String username) {
        return username.equals(currentTurn.get(username));
    }

    /**
     * Switches the active turn to the other player.
     */
    public void switchTurn(String username) {
        String next = opponents.get(username);
        currentTurn.put(username, next);
        currentTurn.put(next, next);
        log.info("Turn switched — now {}'s turn", next);
    }

    /**
     * Processes a move from a player and returns the result.
     * Updates scores if the move scores points, switches turns.
     *
     * @param mover    the player making the move
     * @param position the position/choice they made
     * @return MoveResult containing both player names, updated state, and game-over flag
     */
    public MoveResult processMove(String mover, String position) {
        log.info("Move from {}: {}", mover, position);
        String opponent = opponents.get(mover);

        // TODO: apply move to game state:
        // boolean hit = checkHit(mover, opponent, position);
        // if (hit) scores.merge(mover, points, Integer::sum);
        // boolean gameOver = checkWin(mover);
        boolean gameOver = false; // TODO: replace

        if (!gameOver) switchTurn(mover);

        // TODO: serialise board state for each player's view
        String boardForMover    = "TODO:board-state-for-" + mover;
        String boardForOpponent = "TODO:board-state-for-" + opponent;

        return new MoveResult(mover, opponent, boardForMover, boardForOpponent, gameOver);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    /**
     * GAME_START — send individually to each player (they may see different info).
     * payload[0] = opponent username
     * payload[1] = this player's piece position / own config (if applicable)
     *
     * @param forPlayer  the player receiving this response
     * @param opponent   the other player's username
     */
    public ServerResponse buildGameStartResponse(String forPlayer, String opponent) {
        return ServerResponse.newBuilder()
                .setType("GAME_START")
                .addPayload(opponent)                           // payload[0]: opponent name
                // TODO: add this player's own piece position, board config, etc.
                // .addPayload(getPlayerConfig(forPlayer))
                .build();
    }

    /**
     * BOARD_UPDATE — sent to each player after a move.
     * Each player may receive a different view of the board.
     *
     * @param result     the MoveResult from processMove()
     * @param forPlayer  which player this response is destined for
     */
    public ServerResponse buildBoardUpdate(MoveResult result, String forPlayer) {
        boolean isMyTurn = forPlayer.equals(result.getMover())
                ? false                      // mover just went — now opponent's turn
                : true;                      // opponent goes next
        String boardState = forPlayer.equals(result.getMover())
                ? result.getBoardForMover()
                : result.getBoardForOpponent();

        return ServerResponse.newBuilder()
                .setType("BOARD_UPDATE")
                .addPayload(boardState)
                .addPayload(isMyTurn ? "YOUR_TURN" : "WAIT")
                // TODO: add hit/miss indicator, score delta, etc.
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // MoveResult inner class
    // ════════════════════════════════════════════════════════════════════════

    public static class MoveResult {
        private final String mover;
        private final String opponent;
        private final String boardForMover;
        private final String boardForOpponent;
        private final boolean gameOver;

        public MoveResult(String mover, String opponent,
                          String boardForMover, String boardForOpponent,
                          boolean gameOver) {
            this.mover            = mover;
            this.opponent         = opponent;
            this.boardForMover    = boardForMover;
            this.boardForOpponent = boardForOpponent;
            this.gameOver         = gameOver;
        }

        public String getMover()            { return mover; }
        public String getOpponent()         { return opponent; }
        public String getBoardForMover()    { return boardForMover; }
        public String getBoardForOpponent() { return boardForOpponent; }
        public boolean isGameOver()         { return gameOver; }
    }

    // ════════════════════════════════════════════════════════════════════════
    // Base class implementation
    // ════════════════════════════════════════════════════════════════════════

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
