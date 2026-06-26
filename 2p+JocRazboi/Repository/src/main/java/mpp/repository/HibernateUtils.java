package mpp.repository;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HibernateUtils {

    private static final Logger log = LoggerFactory.getLogger(HibernateUtils.class);
    private static SessionFactory sessionFactory;

    private HibernateUtils() {}

    public static synchronized void configure(Class<?>... entityClasses) {
        if (sessionFactory != null) {
            log.warn("HibernateUtils already configured — ignoring duplicate call");
            return;
        }
        try {
            Configuration config = new Configuration();
            for (Class<?> cls : entityClasses) {
                config.addAnnotatedClass(cls);
            }
            sessionFactory = config.buildSessionFactory();
            log.info("SessionFactory created successfully");
        } catch (Exception e) {
            log.error("Failed to create SessionFactory", e);
            throw new RuntimeException("Failed to create SessionFactory", e);
        }
    }

    public static SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            throw new IllegalStateException("HibernateUtils not configured. Call configure() at startup.");
        }
        return sessionFactory;
    }

    public static synchronized void shutdown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
        }
    }
}
