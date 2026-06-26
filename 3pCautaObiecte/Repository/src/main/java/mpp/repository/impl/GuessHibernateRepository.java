package mpp.repository.impl;

import mpp.model.Guess;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GuessRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GuessHibernateRepository extends AbstractHibernateCrudRepo<Guess, Long>
        implements GuessRepository {

    public GuessHibernateRepository() {
        super(Guess.class);
    }

    @Override
    public List<Guess> findByGameIdAndRound(Long gameId, int round) {
        return em.createQuery(
                        "from Guess g where g.game.id = :gid and g.round = :r", Guess.class)
                .setParameter("gid", gameId)
                .setParameter("r", round)
                .getResultList();
    }

    @Override
    public List<Guess> findByGameIdAndGuesserUsername(Long gameId, String username) {
        return em.createQuery(
                        "from Guess g where g.game.id = :gid and g.guesser.username = :u order by g.round",
                        Guess.class)
                .setParameter("gid", gameId)
                .setParameter("u", username)
                .getResultList();
    }

    @Override
    public List<Guess> findByGameId(Long gameId) {
        return em.createQuery(
                        "from Guess g where g.game.id = :gid order by g.round", Guess.class)
                .setParameter("gid", gameId)
                .getResultList();
    }
}
