package mpp.server.service.dto;

import java.util.Map;

/**
 * Broadcast when a round ends.
 * Contains per-player scores for the round and running totals.
 */
public record RoundEndEvent(
        Long gameId,
        int roundNumber,
        int totalRounds,
        Map<String, Integer> roundScores,    // alias → points earned this round
        Map<String, Integer> totalScores,    // alias → cumulative points
        String roundWinner,                  // alias of player with most points this round (null if tie)
        boolean gameOver                     // true if this was the last round
) {}
