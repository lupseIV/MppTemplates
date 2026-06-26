package mpp.server.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;

/**
 * Abstract base for all game service types (WebSocket / STOMP version).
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
 * 3. WebSocketController already injects GameService — no changes needed there.
 *
 * ── DIFFERENCES FROM gRPC TEMPLATE ───────────────────────────────────────────
 *  - Extends BaseService (which holds SimpMessagingTemplate)
 *  - Returns Map<String,Object> instead of proto ServerResponse
 *  - Uses broadcast("topic", data) and sendToUser(u, "queue", data) from BaseService
 *  - Angular receives plain JSON objects — no proto decoding needed
 *
 * ── SHARED ACROSS ALL GAME TYPES ─────────────────────────────────────────────
 *  - playerCount / roundCount injected from application.properties
 *  - buildClassament() — fill in the TODO, then broadcast("clasament", ...) after every game ends
 *  - finalizeGame()    — sets endTime and saves score; call before buildClassament()
 */
public abstract class GameService extends BaseService {

    // ── From application.properties ──────────────────────────────────────────
    @Value("${game.player-count:3}")
    protected int playerCount;

    @Value("${game.round-count:3}")
    protected int roundCount;

    protected GameService(SimpMessagingTemplate messagingTemplate) {
        super(messagingTemplate);
    }

    // ════════════════════════════════════════════════════════════════════════
    // Shared methods — implemented once, used by all game types
    // ════════════════════════════════════════════════════════════════════════

    /**
     * CLASAMENT — broadcast to ALL clients after any game ends.
     * Returns a Map that Jackson serializes to JSON for Angular.
     *
     * Call broadcast("clasament", buildClassament()) after finalizeGame().
     */
    public Map<String, Object> buildClassament() {
        // TODO: query finished games from DB ordered by score desc:
        // List<Game> games = gameRepo.findFinishedOrdered();
        // List<Map<String,Object>> rows = games.stream().map(g -> Map.of(
        //     "alias", g.getPlayerAlias(),
        //     "score", g.getScore(),
        //     "startTime", g.getStartTime().toString(),
        //     "duration", Duration.between(g.getStartTime(), g.getEndTime()).getSeconds()
        // )).toList();
        // return Map.of("type", "CLASAMENT_UPDATE", "rows", rows);
        return Map.of("type", "CLASAMENT_UPDATE", "rows", java.util.List.of());
    }

    /**
     * Saves endTime and final score to DB.
     * Must be called BEFORE buildClassament() so the row is included.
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
     * Override in subclass to add extra payload.
     */
    public Map<String, Object> buildGameEnd(String username) {
        return Map.of("type", "GAME_END", "score", getScore(username));
    }

    /** Returns the current accumulated score for a player. */
    protected abstract int getScore(String username);
}
