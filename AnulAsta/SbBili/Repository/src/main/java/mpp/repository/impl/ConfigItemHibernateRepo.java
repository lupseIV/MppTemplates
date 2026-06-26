package mpp.repository.impl;

import mpp.model.ConfigItem;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.ConfigItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ConfigItemHibernateRepo extends AbstractHibernateCrudRepo<ConfigItem, Long>
        implements ConfigItemRepository {

    private static final Logger log = LoggerFactory.getLogger(ConfigItemHibernateRepo.class);

    public ConfigItemHibernateRepo() {
        super(ConfigItem.class);
    }

    @Override
    public List<ConfigItem> findByGameId(Long gameId) {
        log.debug("Finding config items for gameId={}", gameId);
        return em.createQuery(
                        "SELECT c FROM ConfigItem c WHERE c.game.id = :gameId ORDER BY c.order",
                        ConfigItem.class)
                .setParameter("gameId", gameId)
                .getResultList();
    }

    @Override
    public List<ConfigItem> findByGameIdAndOwner(Long gameId, String owner) {
        log.debug("Finding config items for gameId={}, owner={}", gameId, owner);
        return em.createQuery(
                        "SELECT c FROM ConfigItem c WHERE c.game.id = :gameId AND c.owner = :owner " +
                                "ORDER BY c.order", ConfigItem.class)
                .setParameter("gameId", gameId)
                .setParameter("owner", owner)
                .getResultList();
    }

    @Override
    public List<ConfigItem> findUnusedByGameIdAndOwner(Long gameId, String owner) {
        log.debug("Finding unused config items for gameId={}, owner={}", gameId, owner);
        return em.createQuery(
                        "SELECT c FROM ConfigItem c WHERE c.game.id = :gameId AND c.owner = :owner " +
                                "AND (c.used = false OR c.used IS NULL) ORDER BY c.order",
                        ConfigItem.class)
                .setParameter("gameId", gameId)
                .setParameter("owner", owner)
                .getResultList();
    }
}
