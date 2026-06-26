package mpp.repository;

import jakarta.persistence.NoResultException;
import mpp.model.Game;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class GameHibernateRepository extends AbstractHibernateCrudRepo<Game, Long>
    implements GameRepository {
    public GameHibernateRepository() {
        super(Game.class);
    }
    @Override
    public Optional<Game> findTopByOrderByIdDesc() {
        log.debug("Finding top Game by order by id desc");

        try {
            Game game = em.createQuery(
                            "SELECT g FROM Game g ORDER BY g.id DESC", Game.class)
                    .setMaxResults(1)
                    .getSingleResult();

            return Optional.of(game);
        } catch (NoResultException e) {
            log.debug("No games found in the database");
            return Optional.empty();
        }
    }
}
