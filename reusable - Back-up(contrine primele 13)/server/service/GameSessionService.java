package mpp.server.service;

import mpp.model.GameStatus;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Game session lifecycle & in-memory state holder.
 *
 * Handles: game creation, status transitions (WAITING → IN_PROGRESS
 * → FINISHED), storing arbitrary per-game data, game-over broadcast.
 * This is the "glue" that ties Lobby + Turn + Round together.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - gameData map: store any subject-specific state here.
 *     Examples:
 *       Board game: "boardValues" → List<Integer>, "positions" → Map<String,Integer>
 *       Grid game:  "airplane_player1" → Position, "guesses" → List<Position>
 *       Word game:  "words" → Map<String,String>, "patterns" → Map<String,String>
 *   - endGame(): adapt what gets persisted to DB and what the
 *     GameOverEvent contains.
 *   - For subjects that need DB persistence: inject repos here
 *     and save state at key moments (game start, each move, game end).
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class GameSessionService {

    private static final Logger log = LoggerFactory.getLogger(GameSessionService.class);

    private final EventService eventService;
    // TODO: inject repos for DB persistence
    // private final GameRepository gameRepo;

    /** Active game sessions */
    private final Map<Long, GameSession> sessions = new ConcurrentHashMap<>();

    private long nextGameId = 1;

    public GameSessionService(EventService eventService) {
        this.eventService = eventService;
    }

    // ── Session state ───────────────────────────────────────────────────

    public static class GameSession {
        public Long gameId;
        public GameStatus status = GameStatus.WAITING;
        public List<String> players = new ArrayList<>();

        /**
         * Generic data store for subject-specific state.
         * Use put/get with string keys. Avoids creating a new class per subject.
         *
         * Examples:
         *   data.put("boardValues", List.of(10, 20, 5, 20, 15, 30));
         *   data.put("positions", new HashMap<String, Integer>());
         *   data.put("words", new HashMap<String, String>());
         */
        public Map<String, Object> data = new HashMap<>();

        @SuppressWarnings("unchecked")
        public <T> T get(String key) { return (T) data.get(key); }
        public void put(String key, Object value) { data.put(key, value); }
    }

    // ── Create game ─────────────────────────────────────────────────────

    /**
     * Create a new game session. Returns the game ID.
     * After this, players can join via LobbyService.
     */
    public Long createGame() {
        Long gameId = nextGameId++;
        GameSession session = new GameSession();
        session.gameId = gameId;
        sessions.put(gameId, session);

        // TODO: persist to DB
        // Game game = Game.builder().status(GameStatus.WAITING).build();
        // gameRepo.save(game);
        // gameId = game.getId();

        log.info("Game created: id={}", gameId);
        return gameId;
    }

    // ── Start game ──────────────────────────────────────────────────────

    /**
     * Transition game to IN_PROGRESS.
     * Call after lobby is ready and any config selection is done.
     */
    public void startGame(Long gameId, List<String> players) {
        GameSession session = getSession(gameId);
        session.status = GameStatus.IN_PROGRESS;
        session.players = new ArrayList<>(players);

        // TODO: persist to DB
        // Game game = gameRepo.findById(gameId).orElseThrow();
        // game.setStatus(GameStatus.IN_PROGRESS);
        // game.setStartedAt(LocalDateTime.now());
        // gameRepo.save(game);

        eventService.broadcast(new Event<>(EventType.GAME_STARTED, gameId));
        log.info("Game started: id={}, players={}", gameId, players);
    }

    // ── End game ────────────────────────────────────────────────────────

    /**
     * Finish the game. Broadcasts GAME_OVER with final results.
     *
     * @param gameId      the game
     * @param winner      winner alias
     * @param finalScores alias → total points
     * @param roundsWon   alias → rounds won count
     */
    public void endGame(Long gameId, String winner,
                        Map<String, Integer> finalScores,
                        Map<String, Integer> roundsWon) {
        GameSession session = getSession(gameId);
        session.status = GameStatus.FINISHED;

        // TODO: persist to DB
        // Game game = gameRepo.findById(gameId).orElseThrow();
        // game.setWinner(winner);
        // game.finish();
        // gameRepo.save(game);

        // TODO: load career totals from DB
        Map<String, Integer> careerTotals = new LinkedHashMap<>(finalScores); // placeholder

        eventService.broadcast(new Event<>(EventType.GAME_OVER,
                new GameOverEvent(gameId, winner, finalScores, roundsWon,
                        careerTotals, List.of())));

        log.info("Game ended: id={}, winner={}", gameId, winner);
    }

    // ── Query ───────────────────────────────────────────────────────────

    public GameSession getSession(Long gameId) {
        GameSession session = sessions.get(gameId);
        if (session == null) throw new RuntimeException("Game not found: " + gameId);
        return session;
    }

    public GameStatus getStatus(Long gameId) {
        return getSession(gameId).status;
    }

    public boolean isInProgress(Long gameId) {
        return getSession(gameId).status == GameStatus.IN_PROGRESS;
    }

    public void cleanup(Long gameId) {
        sessions.remove(gameId);
    }
}
