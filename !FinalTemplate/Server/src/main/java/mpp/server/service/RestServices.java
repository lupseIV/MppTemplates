package mpp.server.service;

import jakarta.transaction.Transactional;
import mpp.model.ConfigItem;
import mpp.model.Round;
import mpp.repository.ConfigItemRepository;
import mpp.repository.RoundRepository;
import mpp.server.service.utils.GridUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RestServices {

    private static final Logger logger = LoggerFactory.getLogger(RestServices.class);

    private final RoundRepository roundRepository;
    private final ConfigItemRepository configItemRepository;

    public RestServices(RoundRepository roundRepository, ConfigItemRepository configItemRepository) {
        this.roundRepository = roundRepository;
        this.configItemRepository = configItemRepository;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // SERVICE REST (1): GET GAME HISTORY & FILTER WINNERS
    // ═════════════════════════════════════════════════════════════════════════
    /**
     * Requirement 5: For a specific game, view all players who won at least M/2 rounds
     * (or won at least 5 points depending on the subject variant).
     * For each qualifying player, display their submitted choices and points earned per round.
     */
    @Transactional
    public List<Round> getGameHistoryFiltered(Long gameId, int totalRounds) {
        logger.info("[REST SERVICE ENTRY] getGameHistoryFiltered called for gameId={}", gameId);

        // 1. Fetch the flat matrix timeline of all round submissions for this game from the custom Hibernate repo
        List<Round> allRounds = roundRepository.findByGameIdOrderByRoundNumberAsc(gameId);

        // 2. Count how many individual round wins (or points threshold) each player achieved
        // For Subject 1: A round win is defined as getting the max points in that specific round iteration
        // Let's group rounds by round number to easily find round-by-round winners
        Map<Integer, List<Round>> roundsByNumber = allRounds.stream()
                .collect(Collectors.groupingBy(Round::getRoundNumber));

        // Track how many rounds each player won
        Map<String, Long> playerWinCounts = roundsByNumber.values().stream()
                .flatMap(roundList -> {
                    // Find the max score achieved in this individual round turn
                    int maxPoints = roundList.stream()
                            .mapToInt(Round::getPointsEarned)
                            .max()
                            .orElse(-1);

                    // Return all players who achieved that max score in this round (ignoring 0 point baselines)
                    return roundList.stream()
                            .filter(r -> r.getPointsEarned() == maxPoints && maxPoints > 0)
                            .map(r -> r.getPlayer().getUsername());
                })
                .collect(Collectors.groupingBy(s -> s, Collectors.counting()));

        // 3. Define the threshold constraint dynamically based on the current subject sheet
        // Subject 1: Must win >= M / 2 rounds (where M is total rounds)
        int roundThreshold = totalRounds / 2;

        // Subject 2 alternative: Change filter condition to check if accumulated points >= 5
        // (You can quickly toggle this logic depending on the paper version in front of you)

        List<String> qualifyingUsernames = playerWinCounts.entrySet().stream()
                .filter(entry -> entry.getValue() >= roundThreshold)
                .map(Map.Entry::getKey)
                .toList();

        // 4. Filter the original timeline list down to include only the timeline details of qualifying players
        List<Round> filteredHistory = allRounds.stream()
                .filter(r -> qualifyingUsernames.contains(r.getPlayer().getUsername()))
                .toList();

        logger.info("[REST SERVICE EXIT] getGameHistoryFiltered returning {} historical rows", filteredHistory.size());
        return filteredHistory;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // SERVICE REST (2): ADD NEW CONFIG ITEMS INDEPENDENTLY
    // ═════════════════════════════════════════════════════════════════════════
    /**
     * Requirement 6: Allows adding a new correct answer for an existing category (Subject 1)
     * or adding a completely new grid movement configuration structure (Subject 2).
     * Validates configuration syntax before executing persistence.
     */
    @Transactional
    public ConfigItem addConfigItemIndependent(String categoryOrType, String contentValue, int points) {
        logger.info("[REST SERVICE ENTRY] addConfigItemIndependent called for type='{}'", categoryOrType);

        // --- SUBJECT 2 VALIDATION RULE (Dense Matrix Grid) ---
        // If your active sheet is Subject 2, you must verify that the contentValue
        // represents a valid dense grid string (e.g., matching length constraints) before saving.
        try {
            // Test parsing via your utility class to safeguard against malformed data string uploads
            int[][] testGrid = GridUtils.deserializeDenseGrid(contentValue);
            if (testGrid.length == 0) {
                throw new IllegalArgumentException("Grid layout configuration structure cannot be empty");
            }
        } catch (Exception e) {
            logger.error("[VALIDATION FAILED] Configuration matrix pattern is malformed: {}", e.getMessage());
            throw new IllegalArgumentException("Invalid layout format syntax string. Use: '1,2|3,4' format.", e);
        }

        // Create and persist the dictionary row record completely isolated from any active Game ID context
        ConfigItem newItem = new ConfigItem();
        newItem.setCategoryOrType(categoryOrType);
        newItem.setContentValue(contentValue);
        newItem.setPoints(points);

        ConfigItem savedItem = configItemRepository.save(newItem);
        logger.info("[REST SERVICE EXIT] Successfully persisted independent ConfigItem ID: {}", savedItem.getId());
        return savedItem;
    }
}