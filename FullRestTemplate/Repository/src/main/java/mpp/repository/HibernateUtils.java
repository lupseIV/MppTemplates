package mpp.repository;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hibernate SessionFactory singleton.
 *
 * Call HibernateUtils.configure(MyEntity.class, ...) once at application startup
 * (e.g. in Server's main()) before any repository is used.
 *
 * hibernate.properties on the classpath is picked up automatically by Hibernate.
 */
public class HibernateUtils {

    private static final Logger log = LoggerFactory.getLogger(HibernateUtils.class);

    private static SessionFactory sessionFactory;

    private HibernateUtils() {}

    /**
     * Build the SessionFactory with the given entity classes.
     * Must be called once before getSessionFactory().
     */
    public static synchronized void configure(Class<?>... entityClasses) {
        if (sessionFactory != null) {
            log.warn("HibernateUtils already configured — ignoring duplicate call");
            return;
        }
        try {
            Configuration config = new Configuration();
            // hibernate.properties is loaded automatically from classpath
            for (Class<?> cls : entityClasses) {
                config.addAnnotatedClass(cls);
                log.debug("Registered entity: {}", cls.getSimpleName());
            }
            sessionFactory = config.buildSessionFactory();
            log.info("SessionFactory created successfully");
        } catch (Exception e) {
            log.error("Failed to create SessionFactory", e);
            throw new RuntimeException("Failed to create SessionFactory", e);
        }
    }

    /**
     * Returns the SessionFactory. Throws if configure() was not called first.
     */
    public static SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            throw new IllegalStateException(
                "HibernateUtils not configured. Call HibernateUtils.configure(...) at startup.");
        }
        return sessionFactory;
    }

    /**
     * Closes the SessionFactory. Call on application shutdown.
     */
    public static synchronized void shutdown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
            log.info("SessionFactory closed");
        }
    }
}
