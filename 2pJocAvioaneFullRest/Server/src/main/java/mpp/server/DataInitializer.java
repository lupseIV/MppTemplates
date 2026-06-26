package mpp.server;

import mpp.model.Player;
import mpp.repository.impl.PlayerHibernateRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerHibernateRepo playerRepo;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(PlayerHibernateRepo playerRepo, PasswordEncoder passwordEncoder) {
        this.playerRepo    = playerRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        createIfAbsent("alice", "alice123");
        createIfAbsent("bob",   "bob123");
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            playerRepo.save(p);
            log.info("Created player: {}", username);
        }
    }
}
