package mpp.repository;

import mpp.model.Choice;

import java.util.List;

public interface ChoiceRepository extends CrudRepository<Choice, Long> {

    /** All choices in a game — for game review / REST endpoints */
    List<Choice> findByGameId(Long gameId);

    /** Choices by a specific player in a game — for REST "player's moves in game X" */
    List<Choice> findByGameIdAndPlayerId(Long gameId, Long playerId);

    /** Choices in a specific round — for round result display */
    List<Choice> findByGameIdAndRoundId(Long gameId, Long roundId);

    /** Choices by a player in a specific round — for per-round scoring */
    List<Choice> findByGameIdAndPlayerIdAndRoundId(Long gameId, Long playerId, Long roundId);
}
