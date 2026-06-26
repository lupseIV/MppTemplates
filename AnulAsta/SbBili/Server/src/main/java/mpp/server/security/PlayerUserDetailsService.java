package mpp.server.security;

import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Concrete UserDetailsService — loads Player from DB for Spring Security authentication.
 */
@Service
public class PlayerUserDetailsService extends AppUserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(PlayerUserDetailsService.class);
    private final PlayerRepository playerRepo;

    public PlayerUserDetailsService(PlayerRepository playerRepo) {
        this.playerRepo = playerRepo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return playerRepo.findByUsername(username)
                .map(p -> {
                    log.info("DEBUG AUTH: user={}, passwordHash={}", p.getUsername(), p.getPassword());
                    return new AppUserDetails(p.getUsername(), p.getPassword());
                });
    }
}
