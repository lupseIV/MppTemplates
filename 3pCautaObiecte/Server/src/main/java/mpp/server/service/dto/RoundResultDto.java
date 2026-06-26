package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

/**
 * Sent after all 3 players have submitted guesses for a round.
 *
 * boards: username -> "_ C _ _ O _ _ _ _" (9 positions, accumulated across rounds)
 * guesses: list of individual guess results for THIS round
 */
public record RoundResultDto(
        Long gameId,
        int round,
        Map<String, String> boards,
        List<GuessResultDto> guesses,
        boolean finished,
        List<ScoreDto> finalScores
) {
    public record GuessResultDto(
            String guesser,
            String target,
            int position,
            String mark,   // "O", "N", or "C"
            int points
    ) {}
}
