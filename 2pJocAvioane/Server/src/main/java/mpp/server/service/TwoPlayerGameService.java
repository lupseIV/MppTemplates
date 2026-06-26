package mpp.server.service;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.model.Player;
import mpp.network.proto.ServerResponse;
import mpp.repository.impl.GameHibernateRepo;
import mpp.repository.impl.PlayerHibernateRepo;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Game type: 2-PLAYER TURN-BASED — "Avioane"
 *
 * Flow:
 *  subscribe()           → LOGIN_OK → switch to game window
 *  sendAction SET_POSITION → tryMatch() → if matched: GAME_START to both; else WAITING
 *  sendAction GUESS        → processMove() → GUESS_RESULT to both; if hit: GAME_END
 */
@Service
public class TwoPlayerGameService extends GameService {

    private final GameHibernateRepo gameRepo;
    private final PlayerHibernateRepo playerRepo;

    // ── Matchmaking ───────────────────────────────────────────────────────────
    record WaitingEntry(String username, int row, int col) {}
    private final AtomicReference<WaitingEntry> waitingEntry = new AtomicReference<>();

    // ── Per-game in-memory state ──────────────────────────────────────────────
    /** username → opponent username */
    private final Map<String, String> opponents = new ConcurrentHashMap<>();

    /** username → their airplane [row, col] */
    private final Map<String, int[]> planePositions = new ConcurrentHashMap<>();

    /** username → username of whoever's turn it is */
    private final Map<String, String> currentTurn = new ConcurrentHashMap<>();

    /** username → DB game UUID */
    private final Map<String, UUID> activeGameId = new ConcurrentHashMap<>();

    public TwoPlayerGameService(GameHibernateRepo gameRepo, PlayerHibernateRepo playerRepo) {
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Matchmaking
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Store this player's airplane position and try to match with a waiting player.
     * Returns the opponent's username if a match was made, or null if still waiting.
     */
    public synchronized String trySetPositionAndMatch(String username, int row, int col) {
        planePositions.put(username, new int[]{row, col});
        WaitingEntry waiting = waitingEntry.getAndSet(null);
        if (waiting != null && !waiting.username().equals(username)) {
            // Match found — waiting player is player1, new player is player2
            createGame(waiting.username(), username);
            return waiting.username();
        } else {
            waitingEntry.set(new WaitingEntry(username, row, col));
            return null;
        }
    }

    private void createGame(String player1, String player2) {
        log.info("Creating game: {} vs {}", player1, player2);

        opponents.put(player1, player2);
        opponents.put(player2, player1);
        currentTurn.put(player1, player1);  // player1 (the waiter) goes first
        currentTurn.put(player2, player1);

        // Persist to DB
        Player p1 = playerRepo.findByUsername(player1).orElseThrow();
        Player p2 = playerRepo.findByUsername(player2).orElseThrow();

        Choice c1 = new Choice();
        c1.setPlayer(p1);
        int[] pos1 = planePositions.get(player1);
        c1.setRowPosition(pos1[0]);
        c1.setColumnPosition(pos1[1]);
        c1.setPlane(true);

        Choice c2 = new Choice();
        c2.setPlayer(p2);
        int[] pos2 = planePositions.get(player2);
        c2.setRowPosition(pos2[0]);
        c2.setColumnPosition(pos2[1]);
        c2.setPlane(true);

        Game game = new Game();
        game.setPlayer1(p1);
        game.setPlayer2(p2);
        game.setStatus(GameStatus.STARTED);
        game.setBoard(new ArrayList<>(List.of(c1, c2)));
        game = gameRepo.save(game);

        activeGameId.put(player1, game.getId());
        activeGameId.put(player2, game.getId());
    }

    // ════════════════════════════════════════════════════════════════════════
    // Game logic
    // ════════════════════════════════════════════════════════════════════════

    public boolean isMyTurn(String username) {
        return username.equals(currentTurn.get(username));
    }

    /**
     * Process a guess. Returns GuessResult with hit/miss and game-over flag.
     */
    public GuessResult processGuess(String guesser, int row, int col) {
        String opponent = opponents.get(guesser);
        int[] opponentPlane = planePositions.get(opponent);

        boolean hit = opponentPlane[0] == row && opponentPlane[1] == col;

        if (!hit) {
            // Switch turns
            currentTurn.put(guesser, opponent);
            currentTurn.put(opponent, opponent);
        }

        return new GuessResult(guesser, opponent, row, col, hit);
    }

    public void finalizeAvioane(String winner, String loser) {
        UUID gameId = activeGameId.get(winner);
        if (gameId == null) return;
        Game game = gameRepo.findById(gameId).orElseThrow();
        Player winnerPlayer = playerRepo.findByUsername(winner).orElseThrow();
        game.setWinner(winnerPlayer);
        game.setStatus(GameStatus.FINISHED);
        gameRepo.update(game);
        log.info("Game {} finished. Winner: {}", gameId, winner);

        // Cleanup
        opponents.remove(winner);
        opponents.remove(loser);
        currentTurn.remove(winner);
        currentTurn.remove(loser);
        activeGameId.remove(winner);
        activeGameId.remove(loser);
        planePositions.remove(winner);
        planePositions.remove(loser);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    /**
     * GAME_START sent to each player separately.
     * payload[0] = opponent username
     * payload[1] = "myRow,myCol"  (own airplane position)
     * payload[2] = firstTurnUsername  (who goes first)
     */
    public ServerResponse buildGameStartResponse(String forPlayer, String opponent) {
        int[] pos = planePositions.get(forPlayer);
        String firstTurn = currentTurn.get(forPlayer); // same for both
        return ServerResponse.newBuilder()
                .setType("GAME_START")
                .addPayload(opponent)
                .addPayload(pos[0] + "," + pos[1])
                .addPayload(firstTurn)
                .build();
    }

    /**
     * GUESS_RESULT sent to both players after every guess.
     * payload[0] = guesserUsername
     * payload[1] = "row,col"
     * payload[2] = "HIT" or "MISS"
     * payload[3] = nextTurnUsername (empty string if game is over)
     */
    public ServerResponse buildGuessResult(GuessResult result) {
        String nextTurn = result.hit() ? "" : currentTurn.getOrDefault(result.guesser(), "");
        return ServerResponse.newBuilder()
                .setType("GUESS_RESULT")
                .addPayload(result.guesser())
                .addPayload(result.row() + "," + result.col())
                .addPayload(result.hit() ? "HIT" : "MISS")
                .addPayload(nextTurn)
                .build();
    }

    /**
     * GAME_END sent to both players.
     * payload[0] = winnerUsername
     */
    public ServerResponse buildGameEndResponse(String winner) {
        return ServerResponse.newBuilder()
                .setType("GAME_END")
                .addPayload(winner)
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Inner types
    // ════════════════════════════════════════════════════════════════════════

    public record GuessResult(String guesser, String opponent, int row, int col, boolean hit) {}

    // ════════════════════════════════════════════════════════════════════════
    // Base class stubs
    // ════════════════════════════════════════════════════════════════════════

    @Override
    protected int getScore(String username) {
        return 0; // not used for Avioane
    }

    @Override
    public void finalizeGame(String username) {
        // not used — use finalizeAvioane(winner, loser) instead
    }
}
