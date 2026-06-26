package mpp.server.service.core;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.model.Position;
import mpp.repository.ConfigItemRepository;
import mpp.repository.PositionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration CRUD — positions on grid + config items (letters, words, cards).
 * Covers REST 2 pattern: "add/modify a configuration".
 *
 * Adapt per subject:
 *   - Validation goes in your MainService or controller BEFORE calling these methods
 *   - E.g. Barcute: validate 3 positions are adjacent before calling addPositions()
 */
@Service
public class ConfigService {

    private static final Logger log = LoggerFactory.getLogger(ConfigService.class);

    private final PositionRepository positionRepo;
    private final ConfigItemRepository configItemRepo;

    public ConfigService(PositionRepository positionRepo,
                         ConfigItemRepository configItemRepo) {
        this.positionRepo = positionRepo;
        this.configItemRepo = configItemRepo;
    }

    // ── Positions (grid-based config) ───────────────────────────────────

    /**
     * Add positions to a game (boats, pits, clue, targets, etc.)
     *
     * @param game   the game entity
     * @param coords list of [row, col] pairs
     * @param owner  who owns these: "boat", "pit", "clue", player alias, etc.
     * @param label  optional label for all positions (e.g. clue text)
     */
    @Transactional
    public List<Position> addPositions(Game game, List<int[]> coords, String owner, String label) {
        List<Position> positions = new ArrayList<>();
        for (int[] coord : coords) {
            Position pos = Position.builder()
                    .game(game)
                    .row(coord[0])
                    .col(coord[1])
                    .owner(owner)
                    .label(label)
                    .build();
            pos = positionRepo.save(pos);
            positions.add(pos);
        }
        log.info("Positions added: gameId={}, owner={}, count={}", game.getId(), owner, coords.size());
        return positions;
    }

    /**
     * Add a single position.
     */
    @Transactional
    public Position addPosition(Game game, int row, int col, String owner, String label) {
        Position pos = Position.builder()
                .game(game)
                .row(row)
                .col(col)
                .owner(owner)
                .label(label)
                .build();
        pos = positionRepo.save(pos);
        log.info("Position added: gameId={}, ({},{}), owner={}", game.getId(), row, col, owner);
        return pos;
    }

    /**
     * Query positions by game + owner.
     */
    public List<Position> getPositions(Long gameId, String owner) {
        return positionRepo.findByGameIdAndOwner(gameId, owner);
    }

    /**
     * Query all positions for a game.
     */
    public List<Position> getAllPositions(Long gameId) {
        return positionRepo.findByGameId(gameId);
    }

    // ── Config items (value-based config) ───────────────────────────────

    /**
     * Add config items with string values (letters, words).
     */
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

    /**
     * Add config items with string + numeric values (letters with scores, cards with strength).
     */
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
     * Deal items to a specific player — creates ConfigItems owned by that player.
     * Returns the dealt items so the caller can broadcast them to that player only.
     *
     * Use for: dealing cards (Razboi), assigning letters (TOM, Letter game),
     * giving words (Memory), assigning targets.
     *
     * @param game     the game entity
     * @param values   the items to deal (card names, letters, words)
     * @param alias    the player receiving the items (used as owner)
     * @return the created ConfigItem list — send this to the player's WebSocket
     */
    @Transactional
    public List<ConfigItem> dealToPlayer(Game game, List<String> values, String alias) {
        return addItems(game, values, alias);
    }

    /**
     * Deal items with numeric values to a specific player.
     * Use for: cards with strength, letters with point values.
     */
    @Transactional
    public List<ConfigItem> dealToPlayerWithValues(Game game, List<String> values,
                                                    List<Integer> numericValues, String alias) {
        return addItemsWithValues(game, values, numericValues, alias);
    }

    /**
     * Mark a config item as used (card played, letter picked, etc.)
     */
    @Transactional
    public void markUsed(ConfigItem item) {
        item.setUsed(true);
        configItemRepo.update(item);
    }

    /**
     * Query items by game + owner.
     */
    public List<ConfigItem> getItems(Long gameId, String owner) {
        return configItemRepo.findByGameIdAndOwner(gameId, owner);
    }

    /**
     * Query unused items by game + owner.
     */
    public List<ConfigItem> getUnusedItems(Long gameId, String owner) {
        return configItemRepo.findUnusedByGameIdAndOwner(gameId, owner);
    }

    /**
     * Query all items for a game.
     */
    public List<ConfigItem> getAllItems(Long gameId) {
        return configItemRepo.findByGameId(gameId);
    }
}
