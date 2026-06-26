package mpp.server.service.core;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.repository.ConfigItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Config item CRUD — cards, letters, words dealt to players or owned by server.
 */
@Service
public class ConfigService {

    private static final Logger log = LoggerFactory.getLogger(ConfigService.class);

    private final ConfigItemRepository configItemRepo;

    public ConfigService(ConfigItemRepository configItemRepo) {
        this.configItemRepo = configItemRepo;
    }

    // ── Add items ───────────────────────────────────────────────────────

    @Transactional
    public List<ConfigItem> addItems(Game game, List<String> values, String owner) {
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
        log.info("Items added: gameId={}, owner={}, count={}", game.getId(), owner, values.size());
        return items;
    }

    @Transactional
    public List<ConfigItem> addItemsWithValues(Game game, List<String> values,
                                                List<Integer> numericValues, String owner) {
        List<ConfigItem> items = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(game)
                    .value(values.get(i))
                    .numericValue(i < numericValues.size() ? numericValues.get(i) : null)
                    .owner(owner)
                    .order(i)
                    .build();
            item = configItemRepo.save(item);
            items.add(item);
        }
        log.info("Items with values added: gameId={}, owner={}, count={}", game.getId(), owner, values.size());
        return items;
    }

    /**
     * Deal items to a player — creates ConfigItems owned by that player.
     */
    @Transactional
    public List<ConfigItem> dealToPlayer(Game game, List<String> values, String alias) {
        return addItems(game, values, alias);
    }

    @Transactional
    public List<ConfigItem> dealToPlayerWithValues(Game game, List<String> values,
                                                    List<Integer> numericValues, String alias) {
        return addItemsWithValues(game, values, numericValues, alias);
    }

    @Transactional
    public void markUsed(ConfigItem item) {
        item.setUsed(true);
        configItemRepo.update(item);
    }

    // ── Queries ─────────────────────────────────────────────────────────

    public List<ConfigItem> getItems(Long gameId, String owner) {
        return configItemRepo.findByGameIdAndOwner(gameId, owner);
    }

    public List<ConfigItem> getUnusedItems(Long gameId, String owner) {
        return configItemRepo.findUnusedByGameIdAndOwner(gameId, owner);
    }

    public List<ConfigItem> getAllItems(Long gameId) {
        return configItemRepo.findByGameId(gameId);
    }
}
