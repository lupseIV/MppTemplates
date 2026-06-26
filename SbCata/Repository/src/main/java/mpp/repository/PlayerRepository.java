package mpp.repository;

import mpp.model.Player;

import java.util.Optional;


public interface PlayerRepository extends CrudRepository<Player, Long> {

    /** Find player by username — used for login/alias validation in every subject */
    Optional<Player> findByUsername(String username);
}
