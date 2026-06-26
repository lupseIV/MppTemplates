package mpp.repository.impl;

import jakarta.persistence.NoResultException;
import mpp.model.ConfigItem;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.ConfigItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ConfigItemHibernateRepo extends AbstractHibernateCrudRepo<ConfigItem, Long>
        implements ConfigItemRepository {

    private static final Logger logger = LoggerFactory.getLogger(ConfigItemHibernateRepo.class);

    public ConfigItemHibernateRepo() {
        super(ConfigItem.class);
    }

    @Override
    public Optional<ConfigItem> findByCategoryOrType(String categoryOrType) {
        logger.info("[REPO ENTRY] findByCategoryOrType called with param: categoryOrType={}", categoryOrType);
        try {
            ConfigItem item = em.createQuery(
                            "SELECT c FROM ConfigItem c WHERE c.categoryOrType = :cat", ConfigItem.class)
                    .setParameter("cat", categoryOrType)
                    .getSingleResult();

            logger.info("[REPO EXIT] findByCategoryOrType found configuration item ID: {}", item.getId());
            return Optional.of(item);
        } catch (NoResultException e) {
            logger.info("[REPO EXIT] findByCategoryOrType found no records for: {}", categoryOrType);
            return Optional.empty();
        }
    }

    @Override
    public List<ConfigItem> findByCategoryOrTypeIn(List<String> categories) {
        logger.info("[REPO ENTRY] findByCategoryOrTypeIn called with params: categories={}", categories);

        List<ConfigItem> results = em.createQuery(
                        "SELECT c FROM ConfigItem c WHERE c.categoryOrType IN :cats", ConfigItem.class)
                .setParameter("cats", categories)
                .getResultList();

        logger.info("[REPO EXIT] findByCategoryOrTypeIn returned {} records", results.size());
        return results;
    }
}