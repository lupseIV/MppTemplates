package mpp.repository;

import mpp.model.Game;

import java.util.List;

public interface GameRepository extends CrudRepository<Game, Long> {
    List<Game> findByIsFinishedFalse();
}