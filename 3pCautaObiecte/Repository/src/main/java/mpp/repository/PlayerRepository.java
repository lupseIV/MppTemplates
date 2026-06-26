package mpp.repository;

import mpp.model.Player;

import java.util.Optional;

public interface PlayerRepository extends CrudRepository<Player, Long> {

    Optional<Player> findByUsername(String username);

}
