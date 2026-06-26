package mpp.server.rest;

import mpp.server.service.TurnBasedGameService;
import mpp.server.service.dto.MoveEvent;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Turn-based game REST controller.
 *
 * Endpoints: join, select config, make move, get state.
 * Broadcasts via TurnBasedGameService → EventService → WebSocket.
 *
 * Adapt per subject:
 *   - Add subject-specific endpoints
 *   - Change request/response shapes
 *   - Add authentication checks (who can do what)
 * ══════════════════════════════════════════════════════════════════
 */
@RestController
@RequestMapping("/api/game")
public class TurnBasedGameController {

    private final TurnBasedGameService gameService;

    public TurnBasedGameController(TurnBasedGameService gameService) {
        this.gameService = gameService;
    }

    // ── Join game ───────────────────────────────────────────────────────

    /**
     * POST /api/game/{gameId}/join
     * Body: { "alias": "ana", "requiredPlayers": 3 }
     */
    @PostMapping("/{gameId}/join")
    public ResponseEntity<?> joinGame(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {
        String alias = (String) body.get("alias");
        int required = ((Number) body.getOrDefault("requiredPlayers", 2)).intValue();

        try {
            TurnBasedGameService.GameState state = gameService.joinGame(gameId, alias, required);
            return ResponseEntity.ok(Map.of(
                    "players", state.playerOrder,
                    "currentCount", state.playerOrder.size(),
                    "requiredCount", state.requiredPlayers,
                    "gameReady", state.playerOrder.size() == state.requiredPlayers
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Select configuration ────────────────────────────────────────────

    /**
     * POST /api/game/{gameId}/select-config
     * Body: { "alias": "ana", "configIndex": 0 }
     */
    @PostMapping("/{gameId}/select-config")
    public ResponseEntity<?> selectConfig(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {
        String alias = (String) body.get("alias");
        int configIndex = ((Number) body.get("configIndex")).intValue();

        try {
            gameService.selectConfig(gameId, alias, configIndex);
            return ResponseEntity.ok(Map.of("status", "config_selected"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Make move ───────────────────────────────────────────────────────

    /**
     * POST /api/game/{gameId}/move
     * Body: { "alias": "ana" }
     *
     * For this subject, the server generates the random number.
     * Adapt body if the player needs to send additional data (e.g. grid position).
     */
    @PostMapping("/{gameId}/move")
    public ResponseEntity<?> makeMove(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {
        String alias = (String) body.get("alias");

        try {
            MoveEvent result = gameService.processMove(gameId, alias);
            return ResponseEntity.ok(result);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Get game state ──────────────────────────────────────────────────

    /**
     * GET /api/game/{gameId}/state
     * Returns current game state for a client reconnecting or refreshing.
     */
    @GetMapping("/{gameId}/state")
    public ResponseEntity<?> getState(@PathVariable Long gameId) {
        try {
            TurnBasedGameService.GameState state = gameService.getState(gameId);
            return ResponseEntity.ok(Map.of(
                    "gameId", state.gameId,
                    "status", state.status,
                    "players", state.playerOrder,
                    "scores", state.scores,
                    "positions", state.positions,
                    "currentRound", state.currentRound,
                    "totalRounds", state.totalRounds,
                    "currentTurn", state.getCurrentTurnAlias(),
                    "boardValues", state.boardValues
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
