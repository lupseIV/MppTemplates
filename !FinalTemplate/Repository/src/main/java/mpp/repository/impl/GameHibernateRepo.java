package mpp.repository.impl;

import mpp.model.Game;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GameHibernateRepo extends AbstractHibernateCrudRepo<Game, Long>
        implements GameRepository {

    private static final Logger logger = LoggerFactory.getLogger(GameHibernateRepo.class);

    public GameHibernateRepo() {
        super(Game.class);
    }

    @Override
    public List<Game> findByIsFinishedFalse() {
        logger.info("[REPO ENTRY] findByIsFinishedFalse initiated");

        List<Game> activeGames = em.createQuery(
                        "SELECT g FROM Game g WHERE g.isFinished = false", Game.class)
                .getResultList();

        logger.info("[REPO EXIT] findByIsFinishedFalse found {} active games", activeGames.size());
        return activeGames;
    }
}