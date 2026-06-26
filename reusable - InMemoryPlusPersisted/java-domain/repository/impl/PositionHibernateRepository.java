package mpp.repository.impl;

import mpp.model.Position;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PositionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class PositionHibernateRepository extends AbstractHibernateCrudRepo<Position, Long>
        implements PositionRepository {

    private static final Logger log = LoggerFactory.getLogger(PositionHibernateRepository.class);

    public PositionHibernateRepository() {
        super(Position.class);
    }

    @Override
    public List<Position> findByGameId(Long gameId) {
        log.debug("Finding positions for gameId={}", gameId);
        return em.createQuery(
                        "SELECT p FROM Position p WHERE p.game.id = :gameId", Position.class)
                .setParameter("gameId", gameId)
                .getResultList();
    }

    @Override
    public List<Position> findByGameIdAndOwner(Long gameId, String owner) {
        log.debug("Finding positions for gameId={}, owner={}", gameId, owner);
        return em.createQuery(
                        "SELECT p FROM Position p WHERE p.game.id = :gameId AND p.owner = :owner",
                        Position.class)
                .setParameter("gameId", gameId)
                .setParameter("owner", owner)
                .getResultList();
    }
}
