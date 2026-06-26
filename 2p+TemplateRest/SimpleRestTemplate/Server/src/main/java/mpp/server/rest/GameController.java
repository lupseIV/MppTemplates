package mpp.server.rest;

import mpp.model.Game;
import mpp.server.service.MainService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Game REST controller — join, move, state, stats.
 * Works with any GameLogic implementation.
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private final MainService mainService;

    public GameController(MainService mainService) {
        this.mainService = mainService;
    }

    // ── Create game ─────────────────────────────────────────────────────

    @PostMapping("/create")
    public ResponseEntity<?> createGame(@RequestBody(required = false) Map<String, Object> body) {
        int totalRounds = 1;
        if (body != null && body.containsKey("totalRounds")) {
            totalRounds = ((Number) body.get("totalRounds")).intValue();
        }
        Game game = mainService.createGame(totalRounds);
        return ResponseEntity.ok(Map.of(
                "id", game.getId(),
                "status", game.getStatus().name()
        ));
    }

    // ── Join game ───────────────────────────────────────────────────────

    @PostMapping("/{gameId}/join")
    public ResponseEntity<?> joinGame(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {
        String alias = (String) body.get("alias");
        int required = ((Number) body.getOrDefault("requiredPlayers", 2)).intValue();

        try {
            Game game = mainService.joinGame(gameId, alias, required);
            return ResponseEntity.ok(Map.of(
                    "gameId", game.getId(),
                    "status", game.getStatus().name(),
                    "players", game.getPlayers().stream()
                            .map(p -> p.getUsername()).toList(),
                    "playerCount", game.getPlayers().size()
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Make move ───────────────────────────────────────────────────────

    @PostMapping("/{gameId}/move")
    public ResponseEntity<?> makeMove(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {
        String alias = (String) body.get("alias");

        try {
            Map<String, Object> result = mainService.processMove(gameId, alias, body);
            return ResponseEntity.ok(result);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Get game state ──────────────────────────────────────────────────

    @GetMapping("/{gameId}/state")
    public ResponseEntity<?> getState(
            @PathVariable Long gameId,
            @RequestParam String alias) {
        try {
            return ResponseEntity.ok(mainService.getGameState(gameId, alias));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── REST stats endpoint (exam point 4) ──────────────────────────────

    @GetMapping("/{gameId}/stats")
    public ResponseEntity<?> getStats(@PathVariable Long gameId) {
        try {
            return ResponseEntity.ok(mainService.getRestData(gameId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── List waiting games ──────────────────────────────────────────────

    @GetMapping("/waiting")
    public ResponseEntity<?> getWaitingGames() {
        var games = mainService.getWaitingGames();
        return ResponseEntity.ok(games.stream().map(g -> Map.of(
                "id", g.getId(),
                "status", g.getStatus().name(),
                "playerCount", g.getPlayers().size()
        )).toList());
    }
}
