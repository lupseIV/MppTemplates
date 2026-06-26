package mpp.server.rest;

import mpp.server.service.MainService;
import mpp.server.service.StatsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for REST 1 (query) and REST 2 (insert with validation).
 *
 * ── ADAPT PER SUBJECT ──────────────────────────────────────────
 *   REST 1: Change query parameters, filtering logic, response DTO
 *   REST 2: Change request body fields, validation rules
 *
 * ── EXAMPLES ────────────────────────────────────────────────────
 *   Subject 1 (TOM):
 *     REST 1: GET /api/stats/players/{alias}/games?minRoundsWon=2
 *             → players who won at least M/2 rounds, with answers + points per round
 *     REST 2: POST /api/config/answers
 *             → { category: "Tari", answer: "Romania", points: 10 }
 *
 *   Subject 2 (Mutari):
 *     REST 1: GET /api/stats/players/{alias}/games?minPoints=5
 *             → games where player won at least 5 points
 *     REST 2: POST /api/config/configurations
 *             → { playerCount: 2, values: [24, 12, 5, 6] }
 */
@RestController
@RequestMapping("/api")
public class GameRestController {

    private static final Logger log = LoggerFactory.getLogger(GameRestController.class);

    private final MainService mainService;

    public GameRestController(MainService mainService) {
        this.mainService = mainService;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  REST 1 — Query endpoint
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Get game history for a player.
     * ★ ADAPT: add subject-specific query params and filtering.
     *
     * Examples:
     *   /api/stats/players/alice/games              → all finished games
     *   /api/stats/players/alice/games?won=true      → only won games
     *   /api/stats/players/alice/games?minPoints=5   → games with >= 5 points
     */
    @GetMapping("/stats/players/{alias}/games")
    public ResponseEntity<List<StatsService.GameSummaryDto>> getPlayerGames(
            @PathVariable String alias,
            @RequestParam(required = false, defaultValue = "false") boolean won) {

        log.info("REST 1: alias={}, won={}", alias, won);

        List<StatsService.GameSummaryDto> results;
        if (won) {
            results = mainService.getWonGames(alias);
        } else {
            results = mainService.getPlayerGames(alias);
        }

        // ★ TODO: add subject-specific filtering here
        // Example: filter by minRoundsWon, minPoints, etc.
        // results = results.stream()
        //     .filter(g -> g.totalPoints() >= minPoints)
        //     .toList();

        return ResponseEntity.ok(results);
    }

    /**
     * Get rounds with details for a specific game + player.
     * Useful for REST 1 "show answers and points per round".
     */
    @GetMapping("/stats/games/{gameId}/players/{alias}/rounds")
    public ResponseEntity<?> getPlayerRounds(
            @PathVariable Long gameId,
            @PathVariable String alias) {

        log.info("REST 1 rounds: gameId={}, alias={}", gameId, alias);
        // Delegate to statsService via mainService
        // ★ TODO: implement in MainService
        return ResponseEntity.ok(Map.of("message", "TODO: implement per subject"));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  REST 2 — Insert with validation
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Add a new configuration/answer/data item.
     * ★ ADAPT: change request body and validation per subject.
     *
     * Example Subject 1 (TOM — add correct answer):
     *   POST /api/config/items
     *   { "category": "Tari", "answer": "Romania", "points": 10 }
     *   Validation: category must exist, answer starts with correct letter
     *
     * Example Subject 2 (Mutari — add configuration):
     *   POST /api/config/items
     *   { "playerCount": 2, "values": [24, 12, 5, 6] }
     *   Validation: values.size() == 2 * playerCount, all > 0
     */
    @PostMapping("/config/items")
    public ResponseEntity<?> addConfigItem(@RequestBody Map<String, Object> body) {
        log.info("REST 2: body={}", body);

        try {
            // ★ TODO: extract fields from body and validate per subject

            // Example validation pattern:
            // String category = (String) body.get("category");
            // String answer = (String) body.get("answer");
            // Integer points = (Integer) body.get("points");
            //
            // if (category == null || category.isBlank()) {
            //     return ResponseEntity.badRequest().body(Map.of("error", "Category is required"));
            // }
            // if (answer == null || answer.isBlank()) {
            //     return ResponseEntity.badRequest().body(Map.of("error", "Answer is required"));
            // }
            // if (points == null || points <= 0) {
            //     return ResponseEntity.badRequest().body(Map.of("error", "Points must be positive"));
            // }
            //
            // // Delegate to mainService
            // var result = mainService.addItemConfig(gameId, List.of(answer), List.of(points), category);
            // return ResponseEntity.status(201).body(result);

            return ResponseEntity.status(201).body(Map.of("message", "TODO: implement per subject"));

        } catch (RuntimeException e) {
            log.warn("REST 2 validation failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
