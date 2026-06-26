package mpp.repository.impl;

import mpp.model.Round;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class RoundHibernateRepo extends AbstractHibernateCrudRepo<Round, Long>
        implements RoundRepository {

    private static final Logger log = LoggerFactory.getLogger(RoundHibernateRepo.class);

    public RoundHibernateRepo() {
        super(Round.class);
    }

    @Override
    public List<Round> findByGameId(Long gameId) {
        log.debug("Finding rounds for gameId={}", gameId);
        return em.createQuery(
                        "SELECT r FROM Round r WHERE r.game.id = :gameId ORDER BY r.roundNumber",
                        Round.class)
                .setParameter("gameId", gameId)
                .getResultList();
    }

    @Override
    public Optional<Round> findByGameIdAndRoundNumber(Long gameId, int roundNumber) {
        log.debug("Finding round for gameId={}, roundNumber={}", gameId, roundNumber);
        return em.createQuery(
                        "SELECT r FROM Round r WHERE r.game.id = :gameId AND r.roundNumber = :roundNumber",
                        Round.class)
                .setParameter("gameId", gameId)
                .setParameter("roundNumber", roundNumber)
                .getResultStream()
                .findFirst();
    }
}
