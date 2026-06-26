package mpp.server.service.dto;

import java.util.List;

/**
 * REST endpoint 4: a player's 3 guesses in a game + points per round.
 */
public record PlayerGuessesDto(
        String username,
        Long gameId,
        List<GuessDetail> guesses
) {
    public record GuessDetail(
            int round,
            String targetUsername,
            int position,
            int points
    ) {}
}
