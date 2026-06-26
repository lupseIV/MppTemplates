package mpp.repository.impl;

import mpp.model.Game;
import mpp.repository.AbstractHibernateCrudRepo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class GameHibernateRepo extends AbstractHibernateCrudRepo<Game, UUID> {

    public GameHibernateRepo() {
        super(Game.class);
    }

    /**
     * Fetch all games where the given player participated.
     * Uses JOIN FETCH to eagerly load all associations needed by REST response.
     */
    public List<Game> findByPlayer(UUID playerId) {
        try (var s = getSession()) {
            return s.createQuery(
                    "select distinct g from Game g " +
                    "left join fetch g.player1 " +
                    "left join fetch g.player2 " +
                    "left join fetch g.board b " +
                    "left join fetch b.player " +
                    "left join fetch g.winner " +
                    "where g.player1.id = :pid or g.player2.id = :pid",
                    Game.class)
                    .setParameter("pid", playerId)
                    .list();
        }
    }
}
