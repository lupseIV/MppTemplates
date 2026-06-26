package mpp.server;

import mpp.repository.HibernateUtils;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;

/**
 * Spring Boot application entry point.
 *
 * If you use Hibernate (ORM), HibernateConfig.initHibernate() is called automatically
 * via @PostConstruct — no manual HibernateUtils.configure() call needed here.
 *
 * If you use JDBC only, call JdbcUtils.configure() here in main().
 */
@SpringBootApplication
@ComponentScan(basePackages = {
        "mpp.server",       // controllers, services, grpc impl
        "mpp.repository"    // repos annotated with @Repository
})
public class ServerApp {

    public static void main(String[] args) {
        // If using plain JDBC (no Hibernate), uncomment:
        // JdbcUtils.configure();

        ConfigurableApplicationContext ctx = SpringApplication.run(ServerApp.class, args);
        ctx.registerShutdownHook();
    }
}
