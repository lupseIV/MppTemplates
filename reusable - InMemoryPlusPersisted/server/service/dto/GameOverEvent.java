package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

/**
 * Broadcast when the game finishes.
 * Contains final standings, round-by-round breakdown, and career totals.
 */
public record GameOverEvent(
        Long gameId,
        String winner,                       // overall winner alias
        Map<String, Integer> finalScores,    // alias → total game points
        Map<String, Integer> roundsWon,      // alias → number of rounds won
        Map<String, Integer> careerTotals,   // alias → all-time career points
        List<RoundSummary> roundSummaries    // per-round breakdown
) {
    public record RoundSummary(
            int roundNumber,
            String roundWinner,
            Map<String, Integer> scores      // alias → points that round
    ) {}
}
