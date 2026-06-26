package mpp.server.config;

import mpp.repository.HibernateUtils;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

@Configuration
public class HibernateConfig {

    @PostConstruct
    public void initHibernate() {
        HibernateUtils.configure(
                // TODO: add your entity classes here, e.g.:
                // Game.class,
                // GamePlayer.class,
                // Guess.class
        );
    }
}
