package mpp.server.service;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.repository.ConfigItemRepository;
import mpp.repository.GameRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
 *   - Change random selection count (3 configs, 5 configs, etc.)
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class ConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationService.class);

    private final ConfigItemRepository configItemRepo;
    private final GameRepository gameRepo;

    public ConfigurationService(ConfigItemRepository configItemRepo,
                                GameRepository gameRepo) {
        this.configItemRepo = configItemRepo;
        this.gameRepo = gameRepo;
    }

    // ── Add configuration items to a game (REST 2) ─────────────────────

    /**
     * Add configuration items to a game with validation.
     * Adapt validation per subject.
     *
     * @param gameId the game to add config to
     * @param values the configuration values (letters, words, positions, etc.)
     * @param owner  who owns these items ("server", player alias, etc.)
     * @return the saved config items
     */
    @Transactional
    public List<ConfigItem> addConfiguration(Long gameId, List<String> values, String owner) {
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));

        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Values cannot be empty");
        }

        List<ConfigItem> items = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(game)
                    .value(values.get(i))
                    .owner(owner)
                    .order(i)
                    .build();
            item = configItemRepo.save(item);
            items.add(item);
        }

        log.info("Configuration added: gameId={}, owner={}, count={}", gameId, owner, values.size());
        return items;
    }

    /**
     * Add configuration items with numeric values (board positions, card values, etc.)
     */
    @Transactional
    public List<ConfigItem> addNumericConfiguration(Long gameId, List<Integer> values, String owner) {
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));

        List<ConfigItem> items = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(game)
                    .value(String.valueOf(values.get(i)))
                    .numericValue(values.get(i))
                    .owner(owner)
                    .order(i)
                    .build();
            item = configItemRepo.save(item);
            items.add(item);
        }

        log.info("Numeric config added: gameId={}, owner={}, values={}", gameId, owner, values);
        return items;
    }

    // ── Query ───────────────────────────────────────────────────────────

    public List<ConfigItem> getByGame(Long gameId) {
        return configItemRepo.findByGameId(gameId);
    }

    public List<ConfigItem> getByGameAndOwner(Long gameId, String owner) {
        return configItemRepo.findByGameIdAndOwner(gameId, owner);
    }

    public List<ConfigItem> getUnused(Long gameId, String owner) {
        return configItemRepo.findUnusedByGameIdAndOwner(gameId, owner);
    }
}
