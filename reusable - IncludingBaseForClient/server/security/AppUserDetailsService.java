package mpp.server.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

/**
 * Abstract — create a concrete @Service subclass that implements findByUsername().
 *
 * Example:
 *   @Service
 *   public class PlayerUserDetailsService extends AppUserDetailsService {
 *       private final PlayerRepo repo;
 *       public PlayerUserDetailsService(PlayerRepo repo) { this.repo = repo; }
 *
 *       @Override
 *       protected Optional<AppUserDetails> findByUsername(String username) {
 *           return repo.findByUsername(username)
 *               .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
 *       }
 *   }
 */
public abstract class AppUserDetailsService implements UserDetailsService {

    @Override
    public final UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    protected abstract Optional<AppUserDetails> findByUsername(String username);
}
