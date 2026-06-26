package mpp.server.config;

import jakarta.persistence.EntityManagerFactory;
import mpp.model.Game;
import mpp.model.Player;
import mpp.model.PlayerState;
import mpp.model.Round;
import mpp.repository.HibernateUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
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
                //TODO add persistent classes here
                Player.class,
                Game.class,
                PlayerState.class,
                Round.class
        );
        return HibernateUtils.getSessionFactory();
    }

    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }
}
