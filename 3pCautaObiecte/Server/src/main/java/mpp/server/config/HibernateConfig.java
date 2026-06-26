package mpp.server.config;

import jakarta.persistence.EntityManagerFactory;
import mpp.model.Game;
import mpp.model.Guess;
import mpp.model.Player;
import mpp.model.PlayerConfig;
import mpp.repository.HibernateUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Builds the SessionFactory from hibernate.properties via HibernateUtils,
 * then exposes it as an EntityManagerFactory bean so @PersistenceContext works.
 *
 * Hibernate 6 SessionFactory implements EntityManagerFactory.
 */
@Configuration
public class HibernateConfig {

    @Bean
    public EntityManagerFactory entityManagerFactory() {
        HibernateUtils.configure(
                Player.class,
                Game.class,
                PlayerConfig.class,
                Guess.class
        );
        return HibernateUtils.getSessionFactory();
    }

    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }
}
