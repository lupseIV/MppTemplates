package mpp.server.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: SINGLE-PLAYER (WebSocket / STOMP version)
 * Subject clue: "un joc cu un jucator", "jucatorul trebuie sa ghiceasca"
 *
 * Flow (in WebSocketController.handleAction):
 *  JOIN    → startGame(username) → sendToUser(u, "notify", buildGameStart(u))
 *                                → sendToUser(u, "notify", buildClassament())
 *  SUBMIT  → processSubmit()    → sendToUser(u, "notify", buildRoundResult(u))
 *          → if done: finalizeGame() → sendToUser(u, "notify", buildGameEnd(u))
 *                                    → broadcast("clasament", buildClassament())
 *
 * TO ACTIVATE: uncomment @Service below (only ONE subclass should have @Service active)
 */
// @Service
public class SinglePlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo   gameRepo;
    // private final ConfigRepo configRepo;
    //
    // public SinglePlayerGameService(SimpMessagingTemplate messaging,
    //                                GameRepo gameRepo, ConfigRepo configRepo) {
    //     super(messaging);
    //     this.gameRepo   = gameRepo;
    //     this.configRepo = configRepo;
    // }

    public SinglePlayerGameService(SimpMessagingTemplate messaging) {
        super(messaging);
    }

    // ── In-memory state ───────────────────────────────────────────────────────
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();
    private final Map<String, Integer> rounds = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Called on JOIN action. Picks config from DB, creates Game entity.
     */
    public void startGame(String username) {
        log.info("Starting single-player game for {}", username);
        scores.put(username, 0);
        rounds.put(username, 1);
        // TODO:
        // Config config = configRepo.findRandom().orElseThrow();
        // Game game = new Game();
        // game.setPlayerAlias(username);
        // game.setConfig(config);
        // game.setStartTime(LocalDateTime.now());
        // gameRepo.save(game);
    }

    /**
     * Processes a player's submission for the current round.
     */
    public void processSubmit(String username, String value) {
        log.info("Submit from {}: {}", username, value);
        // TODO: scoring logic:
        // int points = calculatePoints(username, value);
        // scores.merge(username, points, Integer::sum);
    }

    public boolean isGameFinished(String username) {
        return rounds.getOrDefault(username, 1) > roundCount;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders — return Map, Jackson serializes to JSON
    // ════════════════════════════════════════════════════════════════════════

    public Map<String, Object> buildGameStart(String username) {
        return Map.of("type", "GAME_START"
                // TODO: add config data:
                // , "config", config.getData()
                // , "hint", config.getHint()
        );
    }

    public Map<String, Object> buildRoundResult(String username) {
        int round = rounds.getOrDefault(username, 1);
        int score = scores.getOrDefault(username, 0);
        rounds.put(username, round + 1);
        return Map.of(
                "type", "ROUND_RESULT",
                "score", score,
                "round", round,
                "totalRounds", roundCount
                // TODO: add hint, correct answer, distance, etc.
        );
    }

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
