package mpp.server.rest;

import mpp.model.Game;
import mpp.server.service.MainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * REST controller for game flow actions.
 *
 * Client sends HTTP requests → gets back a direct response.
 * MainService broadcasts state changes to ALL clients via WebSocket (/topic/updates).
 *
 * Pattern:
 *   1. Player calls POST /api/game/join → gets back game state immediately
 *   2. MainService broadcasts "PLAYER_JOINED" to all other clients via WS
 *   3. Player calls POST /api/game/move → gets back move result immediately
 *   4. MainService broadcasts "MOVE_MADE" to all other clients via WS
 *
 * ── ADAPT PER SUBJECT ──────────────────────────────────────────
 *   - Change move request body fields (row, col, value) per subject
 *   - Change config submission fields per subject
 *   - Add new endpoints if needed
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private static final Logger log = LoggerFactory.getLogger(GameController.class);

    private final MainService mainService;

    public GameController(MainService mainService) {
        this.mainService = mainService;
    }

    // ── Create a new game ───────────────────────────────────────────────

    @PostMapping("/create")
    public ResponseEntity<?> createGame(Principal principal) {
        String alias = principal.getName();
        log.info("Create game request from: {}", alias);
        Game game = mainService.createGame();
        return ResponseEntity.ok(Map.of(
                "gameId", game.getId(),
                "status", game.getStatus().name()
        ));
    }

    // ── Join an existing game ───────────────────────────────────────────

    @PostMapping("/join")
    public ResponseEntity<?> joinGame(@RequestBody Map<String, Object> body, Principal principal) {
        String alias = principal.getName();
        Long gameId = ((Number) body.get("gameId")).longValue();
        log.info("Join request: alias={}, gameId={}", alias, gameId);

        try {
            Game game = mainService.joinGame(gameId, alias);
            return ResponseEntity.ok(Map.of(
                    "gameId", game.getId(),
                    "status", game.getStatus().name(),
                    "playersJoined", game.getPlayers().size()
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Get waiting games ───────────────────────────────────────────────

    @GetMapping("/waiting")
    public ResponseEntity<?> getWaitingGames() {
        var games = mainService.getWaitingGames();
        var result = games.stream().map(g -> Map.of(
                "gameId", g.getId(),
                "playersJoined", g.getPlayers().size()
        )).toList();
        return ResponseEntity.ok(result);
    }

    // ── Get game state ──────────────────────────────────────────────────

    @GetMapping("/{gameId}")
    public ResponseEntity<?> getGameState(@PathVariable Long gameId) {
        try {
            Game game = mainService.getGame(gameId);
            return ResponseEntity.ok(Map.of(
                    "gameId", game.getId(),
                    "status", game.getStatus().name(),
                    "currentRound", game.getCurrentRound(),
                    "totalRounds", game.getTotalRounds(),
                    "currentTurn", game.getCurrentTurn() != null ? game.getCurrentTurn() : "",
                    "players", game.getPlayers().stream().map(p -> p.getUsername()).toList()
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Submit a move ───────────────────────────────────────────────────

    /**
     * Generic move handler. Request body fields depend on subject:
     *   Grid game:  { "gameId": 1, "row": 2, "col": 3 }
     *   Value game: { "gameId": 1, "value": "Romania" }
     *   Mixed:      { "gameId": 1, "row": 2, "col": 3, "value": "answer" }
     *
     * ★ ADAPT: change the fields you extract from the body.
     */
    @PostMapping("/move")
    public ResponseEntity<?> makeMove(@RequestBody Map<String, Object> body, Principal principal) {
        String alias = principal.getName();
        Long gameId = ((Number) body.get("gameId")).longValue();
        Integer row = body.get("row") != null ? ((Number) body.get("row")).intValue() : null;
        Integer col = body.get("col") != null ? ((Number) body.get("col")).intValue() : null;
        String value = (String) body.get("value");

        log.info("Move: alias={}, gameId={}, row={}, col={}, value={}", alias, gameId, row, col, value);

        try {
            var result = mainService.processMove(gameId, alias, row, col, value);
            return ResponseEntity.ok(result);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Submit player config (Pattern C — config before start) ──────────

    /**
     * Player submits their config during CONFIGURING phase.
     * Body: { "gameId": 1, "positions": [[0,1], [0,2], [0,3]] }
     *
     * ★ ADAPT: change body structure per subject.
     */
    @PostMapping("/config")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> submitConfig(@RequestBody Map<String, Object> body, Principal principal) {
        String alias = principal.getName();
        Long gameId = ((Number) body.get("gameId")).longValue();
        List<List<Integer>> rawPositions = (List<List<Integer>>) body.get("positions");

        List<int[]> positions = rawPositions.stream()
                .map(p -> new int[]{p.get(0), p.get(1)})
                .toList();

        log.info("Config submitted: alias={}, gameId={}, positions={}", alias, gameId, positions.size());

        try {
            mainService.submitPlayerConfig(gameId, alias, positions);
            return ResponseEntity.ok(Map.of("message", "Config accepted"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
