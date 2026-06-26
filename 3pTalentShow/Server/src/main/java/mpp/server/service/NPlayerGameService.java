package mpp.server.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Game type: N-PLAYER SIMULTANEOUS (WebSocket / STOMP version)
 * Subject clue: "N jucatori", "toti jucatorii trimit", "dupa ce toti au trimis"
 *
 * Flow (in WebSocketController.handleAction):
 *  JOIN    → track player → if all joined: startMultiplayerGame()
 *                         → broadcast("game-start", buildGameStart())
 *  SUBMIT  → recordSubmission() → if all submitted: processRound()
 *          → broadcast("round-result", buildRoundResult()) → resetRound()
 *          → if last round: finalizeGame() for each → broadcast("clasament", buildClassament())
 *
 * TO ACTIVATE: uncomment @Service below (only ONE subclass should have @Service active)
 */
// @Service
public class NPlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo   gameRepo;
    // private final ConfigRepo configRepo;
    //
    // public NPlayerGameService(SimpMessagingTemplate messaging,
    //                           GameRepo gameRepo, ConfigRepo configRepo) {
    //     super(messaging);
    //     this.gameRepo   = gameRepo;
    //     this.configRepo = configRepo;
    // }

    public NPlayerGameService(SimpMessagingTemplate messaging) {
        super(messaging);
    }

    // ── In-memory state ───────────────────────────────────────────────────────
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();
    private final Map<String, String> submissions = new ConcurrentHashMap<>();
    private final AtomicInteger submissionCount = new AtomicInteger(0);
    private int currentRound = 0;

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    public void startMultiplayerGame(Iterable<String> usernames) {
        log.info("Starting N-player game (playerCount={})", playerCount);
        for (String u : usernames) scores.put(u, 0);
        currentRound = 1;
        // TODO: pick config, create Game entity
    }

    /**
     * Records one submission. Returns true when ALL players have submitted.
     */
    public synchronized boolean recordSubmission(String username, String value) {
        submissions.put(username, value);
        int count = submissionCount.incrementAndGet();
        log.info("Submission {}/{} from {}: {}", count, playerCount, username, value);
        return count == playerCount;
    }

    /**
     * Processes all submissions, updates scores.
     * Call AFTER recordSubmission() returns true, BEFORE buildRoundResult().
     */
    public void processRound() {
        log.info("Processing round {} submissions", currentRound);
        // TODO: compare submissions, calculate points:
        // submissions.forEach((username, value) -> {
        //     int points = calculatePoints(username, value, submissions);
        //     scores.merge(username, points, Integer::sum);
        // });
    }

    public void resetRound() {
        submissions.clear();
        submissionCount.set(0);
        currentRound++;
    }

    public boolean isLastRound() {
        return currentRound > roundCount;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    public Map<String, Object> buildGameStart() {
        return Map.of("type", "GAME_START"
                // TODO: add config:
                // , "config", config.getData()
        );
    }

    public Map<String, Object> buildRoundResult() {
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("type", "ROUND_RESULT");
        result.put("round", currentRound);
        result.put("totalRounds", roundCount);
        result.put("scores", new java.util.HashMap<>(scores));
        // TODO: add correct answers, next round config, etc.
        return result;
    }

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
