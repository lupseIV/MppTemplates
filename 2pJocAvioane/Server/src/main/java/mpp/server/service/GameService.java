package mpp.server.service;

import mpp.network.proto.ServerResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;

/**
 * Abstract base for all game service types.
 *
 * ── HOW TO USE ────────────────────────────────────────────────────────────────
 * 1. Pick the concrete subclass that matches your exam's game type:
 *      SinglePlayerGameService  — "un joc cu un jucator", game starts immediately on login
 *      NPlayerGameService       — N players submit simultaneously each round
 *      TwoPlayerGameService     — 2 players, turns alternate, matchmaking on login
 *      RoleBasedGameService     — jury/correctors, each user has a different role
 *
 * 2. Open that file and uncomment its @Service annotation.
 *    Only ONE subclass should have @Service active at a time.
 *
 * 3. ServiceImpl already injects GameService — no changes needed there.
 *
 * ── SHARED ACROSS ALL GAME TYPES ─────────────────────────────────────────────
 *  - playerCount / roundCount injected from application.properties
 *  - buildClassamentResponse() — fill in the TODO, then broadcast after every game ends
 *  - finalizeGame()            — sets endTime and saves score; call before buildClassamentResponse()
 *  - buildGameEndResponse()    — pushed to player(s) when their game finishes
 */
public abstract class GameService {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    // ── From application.properties ──────────────────────────────────────────
    /** Number of players required — change game.player-count in application.properties */
    @Value("${game.player-count:3}")
    protected int playerCount;

    /** Number of rounds — change game.round-count in application.properties */
    @Value("${game.round-count:3}")
    protected int roundCount;

    // ─── Shared repo injection goes here if the repo is used by all types ────
    // (type-specific repos go in the concrete subclass)

    // ════════════════════════════════════════════════════════════════════════
    // Shared methods — implemented once, used by all game types
    // ════════════════════════════════════════════════════════════════════════

    /**
     * CLASAMENT_UPDATE — broadcast to ALL clients after any game ends.
     * Payload rows: "alias|score|startTime|durationSeconds"
     *
     * IMPORTANT: always call this after finalizeGame(), so endTime is already set.
     */
    public ServerResponse buildClassamentResponse() {
        ServerResponse.Builder b = ServerResponse.newBuilder().setType("CLASAMENT_UPDATE");
        // TODO: query finished games from DB ordered by score desc:
        // List<Game> games = gameRepo.findFinishedOrdered();
        // for (Game g : games) {
        //     long dur = Duration.between(g.getStartTime(), g.getEndTime()).getSeconds();
        //     b.addPayload(g.getPlayerAlias() + "|" + g.getScore() + "|" + g.getStartTime() + "|" + dur);
        // }
        return b.build();
    }

    /**
     * Saves endTime and final score to DB.
     * Must be called BEFORE buildClassamentResponse() so the row is included.
     */
    public void finalizeGame(String username) {
        log.info("Finalizing game for {}", username);
        // TODO:
        // Game game = gameRepo.findActiveByPlayer(username).orElseThrow();
        // game.setScore(getScore(username));
        // game.setEndTime(LocalDateTime.now());
        // gameRepo.update(game);
    }

    /**
     * GAME_END — pushed to the player(s) when their game finishes.
     * Override in subclass to add extra payload (e.g. correct answer, final positions).
     */
    public ServerResponse buildGameEndResponse(String username) {
        return ServerResponse.newBuilder()
                .setType("GAME_END")
                .addPayload(String.valueOf(getScore(username)))
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Abstract hook — each subclass provides its own score lookup
    // ════════════════════════════════════════════════════════════════════════

    /** Returns the current accumulated score for a player. */
    protected abstract int getScore(String username);
}
