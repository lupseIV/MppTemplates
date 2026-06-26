package mpp.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"mpp.server", "mpp.repository"})
public class ServerApp {
    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(ServerApp.class, args);
        ctx.registerShutdownHook();
    }
}
