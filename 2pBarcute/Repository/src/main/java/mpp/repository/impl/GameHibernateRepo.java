package mpp.repository.impl;

import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GameHibernateRepo extends AbstractHibernateCrudRepo<Game, Long>
        implements GameRepository {

    private static final Logger log = LoggerFactory.getLogger(GameHibernateRepo.class);

    public GameHibernateRepo() {
        super(Game.class);
    }

    @Override
    public List<Game> findByStatus(GameStatus status) {
        log.debug("Finding games by status={}", status);
        return em.createQuery("SELECT g FROM Game g WHERE g.status = :status", Game.class)
                .setParameter("status", status)
                .getResultList();
    }

    @Override
    public List<Game> findFinishedByPlayerAlias(String alias) {
        log.debug("Finding finished games for player alias={}", alias);
        return em.createQuery(
                        "SELECT g FROM Game g " +
                                "WHERE g.status = :status AND " +
                                "(g.player1.username = :alias OR g.player2.username = :alias)", Game.class)
                .setParameter("status", GameStatus.FINISHED)
                .setParameter("alias", alias)
                .getResultList();
    }

    @Override
    public List<Game> findWonByPlayerAlias(String alias) {
        log.debug("Finding won games for player alias={}", alias);
        return em.createQuery(
                        "SELECT g FROM Game g " +
                                "WHERE g.status = :status AND g.winner = :alias AND " +
                                "(g.player1.username = :alias OR g.player2.username = :alias)",
                        Game.class)
                .setParameter("status", GameStatus.FINISHED)
                .setParameter("alias", alias)
                .getResultList();
    }
}
