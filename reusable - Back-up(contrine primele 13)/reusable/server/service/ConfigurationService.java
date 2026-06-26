package mpp.server.service;

import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Game configuration CRUD + validation service.
 *
 * Handles: storing configs, validating input counts, random selection.
 * Covers REST 2 pattern: "add a new configuration with validation".
 *
 * Adapt per subject:
 *   - Change validation rules (e.g. 2*N values, unique values, ranges)
 *   - Change how configs are stored (DB entity vs in-memory)
 *   - Change random selection count (3 configs, 5 configs, etc.)
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class ConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationService.class);

    // TODO: replace with DB repository
    // For now, in-memory storage for quick prototyping
    private final List<GameConfiguration> configurations = Collections.synchronizedList(new ArrayList<>());
    private long nextId = 1;

    /**
     * Represents a stored game configuration.
     * Adapt fields per subject.
     */
    public record GameConfiguration(
            long id,
            int playerCount,        // N
            List<Integer> values    // 2*N values
    ) {}

    // ── Add configuration (REST 2) ──────────────────────────────────────

    /**
     * Add a new configuration with validation.
     *
     * Default rule: must have exactly 2*N non-null natural values.
     * Adapt validation per subject.
     *
     * @param playerCount number of players (N)
     * @param values      the configuration values
     * @return the saved configuration
     * @throws IllegalArgumentException if validation fails
     */
    public GameConfiguration addConfiguration(int playerCount, List<Integer> values) {
        // Validate player count
        if (playerCount < 2) {
            throw new IllegalArgumentException("Player count must be >= 2, got: " + playerCount);
        }

        int expectedCount = 2 * playerCount;

        // Validate value count
        if (values == null || values.size() != expectedCount) {
            throw new IllegalArgumentException(
                    "Expected " + expectedCount + " values for " + playerCount +
                            " players, but got " + (values == null ? 0 : values.size()));
        }

        // Validate all values are non-null natural numbers (> 0)
        for (int i = 0; i < values.size(); i++) {
            Integer v = values.get(i);
            if (v == null || v <= 0) {
                throw new IllegalArgumentException(
                        "Value at position " + (i + 1) + " must be a positive natural number, got: " + v);
            }
        }

        // TODO: persist to DB
        // ConfigEntity entity = new ConfigEntity();
        // entity.setPlayerCount(playerCount);
        // entity.setValues(values.stream().map(String::valueOf).collect(Collectors.joining(",")));
        // configRepo.save(entity);

        GameConfiguration config = new GameConfiguration(nextId++, playerCount, List.copyOf(values));
        configurations.add(config);

        log.info("Added configuration: N={}, values={}", playerCount, values);
        return config;
    }

    // ── Get random configs for game start ───────────────────────────────

    /**
     * Select random configurations from the DB for players to choose from.
     *
     * @param playerCount N — filters configs matching this player count
     * @param count       how many to pick (default 3)
     * @return list of random configurations
     */
    public List<GameConfiguration> getRandomConfigs(int playerCount, int count) {
        List<GameConfiguration> matching = configurations.stream()
                .filter(c -> c.playerCount() == playerCount)
                .toList();

        if (matching.size() <= count) {
            return matching;
        }

        // Shuffle and pick
        List<GameConfiguration> shuffled = new ArrayList<>(matching);
        Collections.shuffle(shuffled);
        return shuffled.subList(0, count);
    }

    // ── Get all ─────────────────────────────────────────────────────────

    public List<GameConfiguration> getAll() {
        return List.copyOf(configurations);
    }

    public Optional<GameConfiguration> getById(long id) {
        return configurations.stream().filter(c -> c.id() == id).findFirst();
    }
}
