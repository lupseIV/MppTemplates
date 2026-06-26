package mpp.server.config;

import jakarta.persistence.EntityManagerFactory;
import mpp.model.*;
import mpp.repository.HibernateUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class HibernateConfig {

    @Bean
    public EntityManagerFactory entityManagerFactory() {
        HibernateUtils.configure(
                Player.class,
                Game.class,
                Choice.class,
                ConfigItem.class,
                Round.class
        );
        return HibernateUtils.getSessionFactory();
    }

    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }
}
