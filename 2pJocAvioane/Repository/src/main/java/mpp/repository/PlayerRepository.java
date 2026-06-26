package mpp.repository;

import mpp.model.Player;

import java.util.Optional;

public interface PlayerRepository {
    Optional<Player> findByUsername(String username);
}
