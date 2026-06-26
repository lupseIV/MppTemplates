package mpp.repository.impl;

import mpp.model.Player;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PlayerRepository;
import org.hibernate.Session;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class PlayerHibernateRepo extends AbstractHibernateCrudRepo<Player, UUID> implements PlayerRepository {

    public PlayerHibernateRepo() {
        super(Player.class);
    }

    @Override
    public Optional<Player> findByUsername(String username) {
        log.debug("Finding player by username {}", username);
        try(Session session = getSession()) {
            return session.createQuery("from Player p where p.username = :u", Player.class)
                    .setParameter("u", username)
                    .uniqueResultOptional();
        }
    }
}
