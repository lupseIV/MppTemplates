package mpp.repository;

import mpp.model.Game;

import java.util.Optional;

public interface GameRepository extends CrudRepository<Game, Long> {
    Optional<Game> findTopByOrderByIdDesc();
}
