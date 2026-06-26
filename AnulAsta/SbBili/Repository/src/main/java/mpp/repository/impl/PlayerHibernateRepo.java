package mpp.repository.impl;

import mpp.model.Player;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PlayerHibernateRepo extends AbstractHibernateCrudRepo<Player, Long>
        implements PlayerRepository {

    private static final Logger log = LoggerFactory.getLogger(PlayerHibernateRepo.class);

    public PlayerHibernateRepo() {
        super(Player.class);
    }

    @Override
    public Optional<Player> findByUsername(String username) {
        log.debug("Finding player by username={}", username);
        var result = em.createQuery("SELECT p FROM Player p WHERE p.username = :username", Player.class)
                .setParameter("username", username)
                .getResultStream()
                .findFirst();
        log.info("findByUsername('{}') => present={}, password={}", username, result.isPresent(),
                result.map(p -> p.getPassword().substring(0, Math.min(10, p.getPassword().length()))).orElse("N/A"));
        return result;
    }
}
