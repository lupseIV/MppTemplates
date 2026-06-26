package mpp.server.config;

import mpp.repository.JdbcUtils;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

/**
 * Initializes JdbcUtils on startup.
 * Use this INSTEAD OF HibernateConfig when the exam requires plain JDBC.
 * Delete HibernateConfig.java if you use this.
 */
@Configuration
public class JdbcConfig {

    @PostConstruct
    public void initJdbc() {
        JdbcUtils.configure();
    }
}
