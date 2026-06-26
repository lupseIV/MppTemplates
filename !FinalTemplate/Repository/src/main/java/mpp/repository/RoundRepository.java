package mpp.repository;

import mpp.model.Round;
import java.util.List;

public interface RoundRepository extends CrudRepository<Round, Long> {
    List<Round> findByGameIdAndRoundNumber(Long gameId, int roundNumber);

    // Requirement 5 (REST 1): Fetch the entire flat timeline matrix for a specific game
    List<Round> findByGameIdOrderByRoundNumberAsc(Long gameId);

    // Requirement 5 (REST 1 Alternative): Filter the history down to a single player's performance
    List<Round> findByGameIdAndPlayerId(Long gameId, Long playerId);

    List<Object[]> getLeaderboardForGame(Long gameId);
}