package mpp.repository.impl;

import jakarta.persistence.NoResultException;
import mpp.model.Game;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GameRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class GameHibernateRepository extends AbstractHibernateCrudRepo<Game, Long>
 implements GameRepository {
    public GameHibernateRepository() {
        super(Game.class);
    }

    public Optional<Game> findTopByOrderByIdDesc() {
        log.debug("Finding top Game by order by id desc");

        try {
            // Prima interogare: încarcă Game + activePlayers
            Game game = em.createQuery(
                            "SELECT DISTINCT g FROM Game g LEFT JOIN FETCH g.activePlayers ORDER BY g.id DESC", Game.class)
                    .setMaxResults(1)
                    .getSingleResult();

            // A doua interogare: încarcă rounds separat (evităm MultipleBagFetchException)
            em.createQuery(
                            "SELECT DISTINCT g FROM Game g LEFT JOIN FETCH g.rounds WHERE g.id = :id", Game.class)
                    .setParameter("id", game.getId())
                    .getSingleResult();

            return Optional.of(game);
        } catch (NoResultException e) {
            log.debug("No games found in the database");
            return Optional.empty();
        }
    }
}
