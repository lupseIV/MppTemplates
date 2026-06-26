package mpp.server.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

/**
 * Abstract Spring Security UserDetailsService for username-based login.
 *
 * HOW TO USE — in your exam project, create a concrete subclass in the server package:
 *
 *   @Service
 *   public class PlayerUserDetailsService extends AppUserDetailsService {
 *
 *       private final PlayerRepo playerRepo;  // your exam repo
 *
 *       public PlayerUserDetailsService(PlayerRepo playerRepo) {
 *           this.playerRepo = playerRepo;
 *       }
 *
 *       @Override
 *       protected Optional<AppUserDetails> findByUsername(String username) {
 *           return playerRepo.findByUsername(username)   // add this method to your repo
 *               .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
 *       }
 *   }
 *
 * That's it — Spring Security wires the rest automatically via SecurityConfig.
 */
public abstract class AppUserDetailsService implements UserDetailsService {

    @Override
    public final UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found: " + username));
    }

    /**
     * Look up a user by username and return an AppUserDetails if found.
     * Implement this in your concrete subclass using your exam's player repo.
     */
    protected abstract Optional<AppUserDetails> findByUsername(String username);
}
