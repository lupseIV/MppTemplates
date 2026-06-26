package mpp.server.service;

import mpp.network.proto.ServerResponse;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Game type: N-PLAYER SIMULTANEOUS
 * Subject clue: "N jucatori", "toti jucatorii trimit", "dupa ce toti au trimis"
 * Examples: TOM (3 players, letter game), Cauta obiectele (3 players, position guessing),
 *           Razboi (card game), Talent show jury
 *
 * Flow:
 *  subscribe()  → register → if size() == playerCount: startMultiplayerGame() → broadcast GAME_START
 *  sendAction() → recordSubmission() → if all submitted: broadcast ROUND_RESULT → resetRound()
 *               → if last round: finalizeGame() for each player → broadcast CLASAMENT
 *
 * TO ACTIVATE: uncomment @Service below (and make sure no other subclass has @Service active)
 */
// @Service
public class NPlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo   gameRepo;
    // private final ConfigRepo configRepo;
    //
    // public NPlayerGameService(GameRepo gameRepo, ConfigRepo configRepo) {
    //     this.gameRepo   = gameRepo;
    //     this.configRepo = configRepo;
    // }

    // ── In-memory state ───────────────────────────────────────────────────────
    /** username → current accumulated score */
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();

    /** username → submission value for the current round */
    private final Map<String, String> submissions = new ConcurrentHashMap<>();

    /** How many players have submitted this round */
    private final AtomicInteger submissionCount = new AtomicInteger(0);

    /** Current round number (1-based) */
    private int currentRound = 0;

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Called from ServiceImpl.subscribe() when observerManager.size() == playerCount.
     * Picks/generates a config for the first round and initialises scores.
     */
    public void startMultiplayerGame(Iterable<String> usernames) {
        log.info("Starting N-player game (playerCount={})", playerCount);
        for (String u : usernames) scores.put(u, 0);
        currentRound = 1;
        // TODO:
        // Config config = configRepo.findRandom().orElseThrow();
        // Game game = new Game();
        // game.setStartTime(LocalDateTime.now());
        // game.setConfig(config);
        // gameRepo.save(game);
    }

    /**
     * Records one player's submission for the current round.
     * Returns true when ALL playerCount players have submitted — trigger broadcast then.
     *
     * @param username the submitting player
     * @param value    their choice/answer
     */
    public synchronized boolean recordSubmission(String username, String value) {
        submissions.put(username, value);
        int count = submissionCount.incrementAndGet();
        log.info("Submission {}/{} from {}: {}", count, playerCount, username, value);
        return count == playerCount;
    }

    /**
     * Processes all submissions collected this round, updates scores.
     * Call AFTER recordSubmission() returns true, BEFORE buildRoundResultResponse().
     */
    public void processRound() {
        log.info("Processing round {} submissions", currentRound);
        // TODO: compare submissions, calculate points per player:
        // submissions.forEach((username, value) -> {
        //     int points = calculatePoints(username, value, submissions);
        //     scores.merge(username, points, Integer::sum);
        // });
        // Optionally save round results to DB
    }

    /** Clears submission state and advances to the next round. Call after broadcasting results. */
    public void resetRound() {
        submissions.clear();
        submissionCount.set(0);
        currentRound++;
        log.info("Round reset. Now on round {}", currentRound);
    }

    /** True after the last round has been processed. */
    public boolean isLastRound() {
        return currentRound > roundCount;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    /**
     * GAME_START — broadcast to all players when the game begins.
     * Include the initial config so all clients can render the starting state.
     */
    public ServerResponse buildGameStartResponse() {
        return ServerResponse.newBuilder()
                .setType("GAME_START")
                // TODO: add config/letters/board in payload:
                // .addPayload(config.getData())
                .build();
    }

    /**
     * ROUND_RESULT — broadcast after all players submit and processRound() runs.
     * Include each player's score and any round-specific feedback.
     */
    public ServerResponse buildRoundResultResponse() {
        ServerResponse.Builder b = ServerResponse.newBuilder()
                .setType("ROUND_RESULT")
                .addPayload("Round " + currentRound + " of " + roundCount);
        // Encode each player's score: "alias|roundScore|totalScore"
        scores.forEach((u, total) -> b.addPayload(u + "|" + total));
        // TODO: add correct answers, next round config, etc.
        return b.build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Base class implementation
    // ════════════════════════════════════════════════════════════════════════

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
