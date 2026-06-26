package mpp.server.security;

import mpp.repository.impl.PlayerHibernateRepo;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Concrete UserDetailsService — loads players from the Player table.
 * Required by SecurityConfig; also used for HTTP Basic auth on REST endpoints.
 */
@Service
public class PlayerUserDetailsService extends AppUserDetailsService {

    private final PlayerHibernateRepo playerRepo;

    public PlayerUserDetailsService(PlayerHibernateRepo playerRepo) {
        this.playerRepo = playerRepo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return playerRepo.findByUsername(username)
                .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
    }
}
