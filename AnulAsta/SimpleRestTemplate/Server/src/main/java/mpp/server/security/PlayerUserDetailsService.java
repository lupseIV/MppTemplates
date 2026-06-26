package mpp.server.security;

import mpp.repository.PlayerRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Concrete UserDetailsService — loads Player from DB for Spring Security authentication.
 */
@Service
public class PlayerUserDetailsService extends AppUserDetailsService {

    private final PlayerRepository playerRepo;

    public PlayerUserDetailsService(PlayerRepository playerRepo) {
        this.playerRepo = playerRepo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return playerRepo.findByUsername(username)
                .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
    }
}
