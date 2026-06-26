package mpp.repository.impl;

import jakarta.persistence.NoResultException;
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

    private static final Logger logger = LoggerFactory.getLogger(PlayerHibernateRepo.class);

    public PlayerHibernateRepo() {
        super(Player.class);
    }

    @Override
    public Optional<Player> findByUsername(String nickname) {
        logger.info("[REPO ENTRY] findByNickname called with param: nickname={}", nickname);
        try {
            Player player = em.createQuery(
                            "SELECT p FROM Player p WHERE p.username = :nickname", Player.class)
                    .setParameter("nickname", nickname)
                    .getSingleResult();

            logger.info("[REPO EXIT] findByNickname successfully found player: {}", player.getUsername());
            return Optional.of(player);
        } catch (NoResultException e) {
            logger.info("[REPO EXIT] findByNickname found no records for nickname={}", nickname);
            return Optional.empty();
        }
    }
}
