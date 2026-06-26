package mpp.server.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Spring Security UserDetails wrapper.
 * Decoupled from any specific entity — construct it from whatever your Player/User looks like.
 *
 * Usage in your concrete UserDetailsService:
 *   return new AppUserDetails(player.getUsername(), player.getPassword(), List.of("ROLE_USER"));
 */
public class AppUserDetails implements UserDetails {

    private final String username;
    private final String password;
    private final List<GrantedAuthority> authorities;

    public AppUserDetails(String username, String password, List<String> roles) {
        this.username = username;
        this.password = password;
        this.authorities = roles.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }

    /** Convenience constructor — defaults to ROLE_USER */
    public AppUserDetails(String username, String password) {
        this(username, password, List.of("ROLE_USER"));
    }

    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return password; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }

    // For exam purposes all flags return true — override if you add account locking to your schema
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
