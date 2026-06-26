package mpp.server.rest;

import mpp.server.service.ConfigurationService;
import mpp.server.service.ConfigurationService.GameConfiguration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Configuration management REST controller (REST 2 pattern).
 *
 * Endpoints: add config with validation, list configs.
 * Covers any subject that requires "add a new configuration" with
 * input validation (correct count, non-null values, etc.).
 *
 * Adapt per subject:
 *   - Change request shape (what constitutes a "configuration")
 *   - Change validation rules
 *   - Add filtering endpoints
 * ══════════════════════════════════════════════════════════════════
 */
@RestController
@RequestMapping("/api/configurations")
public class ConfigurationController {

    private final ConfigurationService configService;

    public ConfigurationController(ConfigurationService configService) {
        this.configService = configService;
    }

    // ── POST — add configuration with validation ────────────────────────

    /**
     * POST /api/configurations
     * Body: { "playerCount": 3, "values": [10, 20, 5, 20, 15, 30] }
     *
     * Validates: exactly 2*N non-null positive values.
     * Returns 201 on success, 400 with error message on failure.
     */
    @PostMapping
    public ResponseEntity<?> addConfiguration(@RequestBody Map<String, Object> body) {
        try {
            int playerCount = ((Number) body.get("playerCount")).intValue();

            @SuppressWarnings("unchecked")
            List<Integer> values = ((List<Number>) body.get("values"))
                    .stream().map(n -> n == null ? null : n.intValue()).toList();

            GameConfiguration config = configService.addConfiguration(playerCount, values);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "id", config.id(),
                    "playerCount", config.playerCount(),
                    "values", config.values()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid request format"));
        }
    }

    // ── GET — list all configurations ───────────────────────────────────

    @GetMapping
    public ResponseEntity<List<GameConfiguration>> getAll() {
        return ResponseEntity.ok(configService.getAll());
    }

    // ── GET — random configs for game start ─────────────────────────────

    /**
     * GET /api/configurations/random?playerCount=3&count=3
     */
    @GetMapping("/random")
    public ResponseEntity<List<GameConfiguration>> getRandom(
            @RequestParam int playerCount,
            @RequestParam(defaultValue = "3") int count) {
        return ResponseEntity.ok(configService.getRandomConfigs(playerCount, count));
    }
}
