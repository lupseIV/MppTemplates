package mpp.repository.impl;

import mpp.model.Round;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RoundHibernateRepository extends AbstractHibernateCrudRepo<Round, Long>
        implements RoundRepository {

    private static final Logger logger = LoggerFactory.getLogger(RoundHibernateRepository.class);

    public RoundHibernateRepository() {
        super(Round.class);
    }

    @Override
    public List<Round> findByGameIdAndRoundNumber(Long gameId, int roundNumber) {
        logger.info("[REPO ENTRY] findByGameIdAndRoundNumber called with params: gameId={}, roundNumber={}", gameId, roundNumber);

        List<Round> rounds = em.createQuery(
                        "SELECT r FROM Round r WHERE r.game.id = :gameId AND r.roundNumber = :roundNum", Round.class)
                .setParameter("gameId", gameId)
                .setParameter("roundNum", roundNumber)
                .getResultList();

        logger.info("[REPO EXIT] findByGameIdAndRoundNumber returned {} player action rows", rounds.size());
        return rounds;
    }

    @Override
    public List<Round> findByGameIdOrderByRoundNumberAsc(Long gameId) {
        logger.info("[REPO ENTRY] findByGameIdOrderByRoundNumberAsc called with param: gameId={}", gameId);

        List<Round> historyTimeline = em.createQuery(
                        "SELECT r FROM Round r WHERE r.game.id = :gameId ORDER BY r.roundNumber ASC", Round.class)
                .setParameter("gameId", gameId)
                .getResultList();

        logger.info("[REPO EXIT] findByGameIdOrderByRoundNumberAsc generated timeline with {} entries", historyTimeline.size());
        return historyTimeline;
    }

    @Override
    public List<Round> findByGameIdAndPlayerId(Long gameId, Long playerId) {
        logger.info("[REPO ENTRY] findByGameIdAndPlayerId called with params: gameId={}, playerId={}", gameId, playerId);

        List<Round> playerTimeline = em.createQuery(
                        "SELECT r FROM Round r WHERE r.game.id = :gameId AND r.player.id = :playerId ORDER BY r.roundNumber ASC", Round.class)
                .setParameter("gameId", gameId)
                .setParameter("playerId", playerId)
                .getResultList();

        logger.info("[REPO EXIT] findByGameIdAndPlayerId caught {} target rows", playerTimeline.size());
        return playerTimeline;
    }

    @Override
    public List<Object[]> getLeaderboardForGame(Long gameId) {
        logger.info("[REPO ENTRY] getLeaderboardForGame compiling matrix scores for gameId={}", gameId);

        List<Object[]> leaderboard = em.createQuery(
                        "SELECT r.player.username, SUM(r.pointsEarned) " +
                                "FROM Round r " +
                                "WHERE r.game.id = :gameId " +
                                "GROUP BY r.player.username " +
                                "ORDER BY SUM(r.pointsEarned) DESC", Object[].class)
                .setParameter("gameId", gameId)
                .getResultList();

        logger.info("[REPO EXIT] getLeaderboardForGame parsed {} records successfully", leaderboard.size());
        return leaderboard;
    }
}