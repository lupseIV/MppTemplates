package mpp.repository.impl;

import mpp.model.Choice;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.ChoiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ChoiceHibernateRepo extends AbstractHibernateCrudRepo<Choice, Long>
        implements ChoiceRepository {

    private static final Logger log = LoggerFactory.getLogger(ChoiceHibernateRepo.class);

    public ChoiceHibernateRepo() {
        super(Choice.class);
    }

    @Override
    public List<Choice> findByGameId(Long gameId) {
        log.debug("Finding choices for gameId={}", gameId);
        return em.createQuery(
                        "SELECT c FROM Choice c WHERE c.game.id = :gameId ORDER BY c.order", Choice.class)
                .setParameter("gameId", gameId)
                .getResultList();
    }

    @Override
    public List<Choice> findByGameIdAndPlayerId(Long gameId, Long playerId) {
        log.debug("Finding choices for gameId={}, playerId={}", gameId, playerId);
        return em.createQuery(
                        "SELECT c FROM Choice c WHERE c.game.id = :gameId AND c.player.id = :playerId " +
                                "ORDER BY c.order", Choice.class)
                .setParameter("gameId", gameId)
                .setParameter("playerId", playerId)
                .getResultList();
    }

    @Override
    public List<Choice> findByGameIdAndRoundId(Long gameId, Long roundId) {
        log.debug("Finding choices for gameId={}, roundId={}", gameId, roundId);
        return em.createQuery(
                        "SELECT c FROM Choice c WHERE c.game.id = :gameId AND c.round.id = :roundId " +
                                "ORDER BY c.order", Choice.class)
                .setParameter("gameId", gameId)
                .setParameter("roundId", roundId)
                .getResultList();
    }

    @Override
    public List<Choice> findByGameIdAndPlayerIdAndRoundId(Long gameId, Long playerId, Long roundId) {
        log.debug("Finding choices for gameId={}, playerId={}, roundId={}", gameId, playerId, roundId);
        return em.createQuery(
                        "SELECT c FROM Choice c WHERE c.game.id = :gameId " +
                                "AND c.player.id = :playerId AND c.round.id = :roundId " +
                                "ORDER BY c.order", Choice.class)
                .setParameter("gameId", gameId)
                .setParameter("playerId", playerId)
                .setParameter("roundId", roundId)
                .getResultList();
    }
}
