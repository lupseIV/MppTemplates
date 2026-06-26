package mpp.server;

import mpp.model.Player;
import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Handles player creation in its own transaction so that
 * a failure in seed data doesn't roll back player inserts.
 */
@Service
public class PlayerSeeder {

    private static final Logger log = LoggerFactory.getLogger(PlayerSeeder.class);

    private final PlayerRepository playerRepo;
    private final PasswordEncoder passwordEncoder;

    public PlayerSeeder(PlayerRepository playerRepo, PasswordEncoder passwordEncoder) {
        this.playerRepo = playerRepo;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Creates playerN / passN for N = 1..count.
     * Runs in its own transaction — commits independently of the caller.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createPlayers(int count) {
        for (int i = 1; i <= count; i++) {
            createIfAbsent("player" + i, "pass" + i);
        }
    }

    /**
     * Creates players with specific usernames. Password = username + "123".
     * Runs in its own transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createPlayersWithNames(List<String> names) {
        for (String name : names) {
            createIfAbsent(name, name + "123");
        }
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            playerRepo.save(p);
            log.info("Created test player: {} / {}", username, rawPassword);
        }
    }
}
