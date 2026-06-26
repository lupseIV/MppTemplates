package mpp.server.service.dto;

/**
 * Broadcast after a player makes a move/choice in a turn-based game.
 * Carries enough info for all clients to update their view.
 *
 * Adapt fields per subject:
 *   - Board game: generatedValue = dice/random roll, newPosition, points
 *   - Card game: generatedValue = card played, result, points
 *   - Grid game: row, col, result, points
 */
public record MoveEvent(
        Long gameId,
        int roundNumber,
        String playerAlias,
        String generatedValue,    // what was generated/played (e.g. "5", "K", "A")
        Integer newPosition,      // player's new position (board games) — null if N/A
        String result,            // "FREE", "OCCUPIED", "WRAPPED", "HIT", "MISS", etc.
        int pointsEarned,         // points from this specific move
        int playerTotalPoints,    // player's running total
        String nextTurn           // alias of next player (null if round/game over)
) {}
