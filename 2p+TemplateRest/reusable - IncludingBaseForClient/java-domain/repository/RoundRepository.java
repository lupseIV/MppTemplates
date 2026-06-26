package mpp.repository;

import mpp.model.Round;

import java.util.List;
import java.util.Optional;

public interface RoundRepository extends CrudRepository<Round, Long> {

    /** All rounds for a game — for game review / REST endpoints */
    List<Round> findByGameId(Long gameId);

    /** Specific round by number — for "get round N of game X" */
    Optional<Round> findByGameIdAndRoundNumber(Long gameId, int roundNumber);
}
