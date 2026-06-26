package mpp.repository;

import mpp.model.Guess;

import java.util.List;

public interface GuessRepository extends CrudRepository<Guess, Long> {
    List<Guess> findByGameIdAndRound(Long gameId, int round);
    List<Guess> findByGameIdAndGuesserUsername(Long gameId, String username);
    List<Guess> findByGameId(Long gameId);
}
