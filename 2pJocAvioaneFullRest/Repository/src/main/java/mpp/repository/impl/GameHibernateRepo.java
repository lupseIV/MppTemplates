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

    public List<Game> findByPlayer(UUID playerId) {
        try (var s = getSession()) {
            return s.createQuery(
                    "select distinct g from Game g " +
                    "left join fetch g.player1 " +
                    "left join fetch g.player2 " +
                    "left join fetch g.winner " +
                    "left join fetch g.choices c " +
                    "left join fetch c.player " +
                    "left join fetch c.planeOwner " +
                    "where g.player1.id = :pid or g.player2.id = :pid", Game.class)
                    .setParameter("pid", playerId)
                    .list();
        }
    }
}
