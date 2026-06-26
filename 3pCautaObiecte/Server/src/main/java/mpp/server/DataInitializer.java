package mpp.server;

import mpp.model.Player;
import mpp.repository.impl.PlayerHibernateRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates default test players on startup if they don't already exist.
 * alice / alice123  and  bob / bob123
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerHibernateRepo playerRepo;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(PlayerHibernateRepo playerRepo, PasswordEncoder passwordEncoder) {
        this.playerRepo = playerRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        createIfAbsent("alice", "alice123");
        createIfAbsent("bob",   "bob123");
        createIfAbsent("bil",   "bil123");
        createIfAbsent("tom",   "tom123");
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            playerRepo.save(p);
            log.info("Created test player: {}", username);
        }
    }
}
