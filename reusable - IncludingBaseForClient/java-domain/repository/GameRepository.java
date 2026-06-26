package mpp.repository;

import mpp.model.Game;
import mpp.model.GameStatus;

import java.util.List;

public interface GameRepository extends CrudRepository<Game, Long> {

    /** Find games by status — used to find WAITING games for joining */
    List<Game> findByStatus(GameStatus status);

    /** Find all finished games where a player participated — for REST 1 (player history) */
    List<Game> findFinishedByPlayerAlias(String alias);

    /** Find all finished games where a player won — for filtered REST queries */
    List<Game> findWonByPlayerAlias(String alias);
}
