package mpp.server.config;

import mpp.repository.JdbcUtils;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

/**
 * Initializes plain JDBC connection via JdbcUtils.
 * Use this instead of (or alongside) HibernateConfig when using AbstractJdbcCrudRepo.
 *
 * If you're using BOTH Hibernate and JDBC repos in the same exam,
 * keep both HibernateConfig and JdbcConfig — they read different properties files
 * and don't interfere with each other.
 *
 * If you only use JDBC, delete HibernateConfig and keep only this.
 */
@Configuration
public class JdbcConfig {

    @PostConstruct
    public void initJdbc() {
        JdbcUtils.configure();  // reads jdbc.properties from classpath
    }
}
