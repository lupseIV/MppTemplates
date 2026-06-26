package mpp.repository.impl;

import mpp.model.PlayerConfig;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.PlayerConfigRepository;
import org.springframework.stereotype.Repository;

@Repository
public class PlayerConfigHibernateRepo extends AbstractHibernateCrudRepo<PlayerConfig, Long>
        implements PlayerConfigRepository {
    public PlayerConfigHibernateRepo() {
        super(PlayerConfig.class);
    }
}
