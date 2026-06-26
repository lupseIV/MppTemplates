package mpp.repository.impl;

import mpp.model.Player;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PlayerRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
@Repository
public class PlayerHibernateRepo extends AbstractHibernateCrudRepo<Player, Long>
    implements PlayerRepository {

    public PlayerHibernateRepo() {
        super(Player.class);
    }

    @Override
    public Optional<Player> findByUsername(String username) {
        log.debug("Finding player by username: {}", username);
        return em.createQuery("from Player p where p.username = :u", Player.class)
                .setParameter("u", username)
                .getResultList()
                .stream().findFirst();
    }
}
