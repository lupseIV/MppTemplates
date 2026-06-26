package mpp.repository.impl;

import mpp.model.Game;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GameRepository;
import org.springframework.stereotype.Repository;

@Repository
public class GameHibernateRepository extends AbstractHibernateCrudRepo<Game, Long>
        implements GameRepository {
    public GameHibernateRepository() {
        super(Game.class);
    }
}
