package mpp.repository.impl;

import mpp.model.Player;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PlayerRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PlayerHibernateRepository extends AbstractHibernateCrudRepo<Player, Long>
    implements PlayerRepository {
    public PlayerHibernateRepository() {
        super(Player.class);
    }

    @Override
    public Optional<Player> findByUsername(String username) {
        log.debug("Finding player by username: {}", username);
        return em.createQuery("SELECT p FROM Player p WHERE p.username = :username", Player.class)
                .setParameter("username", username)
                .getResultList()
                .stream().findFirst();
    }
}
