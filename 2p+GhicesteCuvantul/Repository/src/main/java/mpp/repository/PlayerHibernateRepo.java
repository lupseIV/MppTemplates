package mpp.repository;

import mpp.model.Player;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PlayerHibernateRepo extends AbstractHibernateCrudRepo<Player,Long>
    implements PlayerRepository {

    public PlayerHibernateRepo() {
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
