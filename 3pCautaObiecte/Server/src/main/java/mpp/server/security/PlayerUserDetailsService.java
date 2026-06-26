package mpp.server.security;

import mpp.repository.PlayerRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PlayerUserDetailsService extends AppUserDetailsService {

    private final PlayerRepository playerRepository;

    public PlayerUserDetailsService(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return playerRepository.findByUsername(username)
                .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
    }
}
