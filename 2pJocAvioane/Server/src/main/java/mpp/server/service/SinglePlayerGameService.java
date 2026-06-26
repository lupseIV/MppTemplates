package mpp.server.service;

import mpp.network.proto.ServerResponse;
// import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: SINGLE-PLAYER
 * Subject clue: "un joc cu un jucator", "jucatorul trebuie sa ghiceasca"
 *
 * Flow:
 *  subscribe()  → startGame(username) → push GAME_START + CLASAMENT to this player
 *  sendAction() → processSubmit()     → send ROUND_RESULT to this player only
 *               → if done: finalizeGame() → send GAME_END → broadcast CLASAMENT (all clients)
 *
 * Sending to ONE player:   observerManager.send(username, response)
 * Sending to ALL clients:  observerManager.broadcast(response)   ← clasament only
 *
 * TO ACTIVATE: uncomment @Service below (and make sure no other subclass has @Service active)
 */
// @Service
public class SinglePlayerGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final GameRepo   gameRepo;
    // private final ConfigRepo configRepo;
    //
    // public SinglePlayerGameService(GameRepo gameRepo, ConfigRepo configRepo) {
    //     this.gameRepo   = gameRepo;
    //     this.configRepo = configRepo;
    // }

    // ── In-memory state ───────────────────────────────────────────────────────
    /** username → current score */
    private final Map<String, Integer> scores = new ConcurrentHashMap<>();

    /** username → current round (1-based) */
    private final Map<String, Integer> rounds = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Game lifecycle
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Called from ServiceImpl.subscribe() right after registering the observer.
     * Picks a random config from DB, creates a Game entity with startTime = now.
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
     * Processes a player's action for the current round.
     * Update scores map here; DO NOT save to DB until finalizeGame().
     *
     * @param username the acting player
     * @param value    what they submitted (position, guess, word, etc.)
     */
    public void processSubmit(String username, String value) {
        log.info("Submit from {}: {}", username, value);
        // TODO: scoring logic — example:
        // int points = calculatePoints(username, value);
        // scores.merge(username, points, Integer::sum);
        // save submission to DB if required by the subject
    }

    /** True when the player has completed all rounds. */
    public boolean isGameFinished(String username) {
        return rounds.getOrDefault(username, 1) > roundCount;
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    /**
     * GAME_START — push to this player right after startGame().
     * Include the config data so the client can render the initial board/clue.
     */
    public ServerResponse buildGameStartResponse(String username) {
        return ServerResponse.newBuilder()
                .setType("GAME_START")
                // TODO: add config payload, e.g.:
                // .addPayload(config.getData())
                // .addPayload(config.getHint())
                .build();
    }

    /**
     * ROUND_RESULT — push to this player after processSubmit().
     * Include round feedback (score delta, hint, correct answer, etc.).
     */
    public ServerResponse buildRoundResultResponse(String username) {
        int round = rounds.getOrDefault(username, 1);
        int score = scores.getOrDefault(username, 0);
        rounds.put(username, round + 1); // advance to next round
        return ServerResponse.newBuilder()
                .setType("ROUND_RESULT")
                .addPayload(String.valueOf(score))
                .addPayload("Round " + round + " of " + roundCount)
                // TODO: add hint, correct position, distance, etc.
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Base class implementation
    // ════════════════════════════════════════════════════════════════════════

    @Override
    protected int getScore(String username) {
        return scores.getOrDefault(username, 0);
    }
}
