package mpp.server.config;

import mpp.server.security.AppUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AppUserDetailsService userDetailsService;

    public SecurityConfig(AppUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * CORS configuration — allows the Angular dev server at localhost:4200.
     *
     * To allow additional origins (e.g. production URL), add to allowedOrigins:
     *   config.setAllowedOrigins(List.of("http://localhost:4200", "https://myapp.com"));
     *
     * To allow all origins during development (less safe, not recommended for production):
     *   config.setAllowedOriginPatterns(List.of("*"));
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Angular dev server origin — change port if ng serve uses a different one
        config.setAllowedOrigins(List.of("http://localhost:4200"));

        // Allowed HTTP methods — extend if you add more REST verbs
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        // Allow all headers — required for Content-Type, Authorization, etc.
        config.setAllowedHeaders(List.of("*"));

        // Allow cookies/auth headers to be sent cross-origin
        config.setAllowCredentials(true);

        // How long the browser caches preflight responses (in seconds)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Apply to all API endpoints
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Wire in the CORS configuration above — must come before csrf disable
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // Disable CSRF — stateless REST API, no browser session
            .csrf(AbstractHttpConfigurer::disable)

            // Stateless sessions — no HTTP session created or used
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth
                // OPTION A — permit everything (simplest for exam, uncomment if needed):
                // .anyRequest().permitAll()

                // OPTION B — selectively secure endpoints (default):
                .requestMatchers("/api/auth/**").permitAll()   // login/register open
                .anyRequest().authenticated()                  // everything else requires auth
            )

            // HTTP Basic auth — credentials sent as Base64 in Authorization header
            // Works out of the box with Postman (set auth type to Basic)
            .httpBasic(basic -> {});

        return http.build();
    }
}
