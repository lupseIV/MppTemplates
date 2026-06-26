package mpp.server.service;

import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.model.Player;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Game session lifecycle & in-memory state holder.
 *
 * Handles: game creation, status transitions (WAITING → IN_PROGRESS
 * → FINISHED), storing arbitrary per-game data, game-over broadcast.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - gameData map: store any subject-specific state here.
 *   - endGame(): adapt what gets persisted to DB and what the
 *     GameOverEvent contains.
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class GameSessionService {

    private static final Logger log = LoggerFactory.getLogger(GameSessionService.class);

    private final EventService eventService;
    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;

    /** Active game sessions (in-memory for fast access during gameplay) */
    private final Map<Long, GameSession> sessions = new ConcurrentHashMap<>();

    public GameSessionService(EventService eventService,
                              GameRepository gameRepo,
                              PlayerRepository playerRepo) {
        this.eventService = eventService;
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    // ── Session state ───────────────────────────────────────────────────

    public static class GameSession {
        public Long gameId;
        public GameStatus status = GameStatus.WAITING;
        public List<String> players = new ArrayList<>();

        /**
         * Generic data store for subject-specific state.
         * Use put/get with string keys. Avoids creating a new class per subject.
         */
        public Map<String, Object> data = new HashMap<>();

        @SuppressWarnings("unchecked")
        public <T> T get(String key) { return (T) data.get(key); }
        public void put(String key, Object value) { data.put(key, value); }
    }

    // ── Create game ─────────────────────────────────────────────────────

    @Transactional
    public Long createGame() {
        Game game = Game.builder().status(GameStatus.WAITING).build();
        game = gameRepo.save(game);
        Long gameId = game.getId();

        GameSession session = new GameSession();
        session.gameId = gameId;
        sessions.put(gameId, session);

        log.info("Game created: id={}", gameId);
        return gameId;
    }

    // ── Start game ──────────────────────────────────────────────────────

    @Transactional
    public void startGame(Long gameId, List<String> players) {
        GameSession session = getSession(gameId);
        session.status = GameStatus.IN_PROGRESS;
        session.players = new ArrayList<>(players);

        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setStartedAt(LocalDateTime.now());

        // Link players to game
        for (String alias : players) {
            playerRepo.findByUsername(alias).ifPresent(p -> game.getPlayers().add(p));
        }
        gameRepo.update(game);

        eventService.broadcast(new Event<>(EventType.GAME_STARTED, gameId));
        log.info("Game started: id={}, players={}", gameId, players);
    }

    // ── End game ────────────────────────────────────────────────────────

    @Transactional
    public void endGame(Long gameId, String winner,
                        Map<String, Integer> finalScores,
                        Map<String, Integer> roundsWon) {
        GameSession session = getSession(gameId);
        session.status = GameStatus.FINISHED;

        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
        game.setWinner(winner);
        game.finish();
        gameRepo.update(game);

        Map<String, Integer> careerTotals = new LinkedHashMap<>(finalScores);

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
