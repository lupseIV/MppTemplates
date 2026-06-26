package mpp.server.rest;

import mpp.server.service.PlayerStatsService;
import mpp.server.service.PlayerStatsService.CareerStats;
import mpp.server.service.PlayerStatsService.GameSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Player stats REST controller (REST 1 pattern).
 *
 * Endpoints: filtered game history, career stats.
 * Covers any subject that requires "for player X, show games matching Y
 * with per-round breakdown".
 *
 * Adapt per subject:
 *   - Change filter parameters (min points, date range, opponent)
 *   - Change response shape (what details per game/round)
 *   - Add additional query endpoints
 * ══════════════════════════════════════════════════════════════════
 */
@RestController
@RequestMapping("/api/players")
public class PlayerStatsController {

    private final PlayerStatsService statsService;

    public PlayerStatsController(PlayerStatsService statsService) {
        this.statsService = statsService;
    }

    // ── REST 1: Filtered game history ───────────────────────────────────

    /**
     * GET /api/players/{alias}/games?minPoints=5
     *
     * Returns games where player won with at least minPoints.
     * Each game includes: number of rounds, position per round,
     * points per round, percentage per round.
     */
    @GetMapping("/{alias}/games")
    public ResponseEntity<?> getPlayerGames(
            @PathVariable String alias,
            @RequestParam(defaultValue = "5") int minPoints) {
        try {
            List<GameSummary> games = statsService.getWonGamesWithMinPoints(alias, minPoints);
            return ResponseEntity.ok(Map.of(
                    "player", alias,
                    "minPoints", minPoints,
                    "gameCount", games.size(),
                    "games", games
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Career stats ────────────────────────────────────────────────────

    /**
     * GET /api/players/{alias}/stats
     */
    @GetMapping("/{alias}/stats")
    public ResponseEntity<CareerStats> getCareerStats(@PathVariable String alias) {
        return ResponseEntity.ok(statsService.getCareerStats(alias));
    }
}
