package mpp.server.config;

import mpp.server.security.AppUserDetailsService;
import mpp.server.security.JwtCookieFilter;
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
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security configuration with JWT HTTP-only cookie authentication.
 *
 * ── THREE MODES ──────────────────────────────────────────────────────────────
 *
 *   MODE A — USERNAME + PASSWORD + JWT COOKIE (default):
 *     Full auth. Keep everything as-is.
 *     Requires: AppUserDetailsService, AppUserDetails, PlayerUserDetailsService.
 *
 *   MODE B — NICKNAME-ONLY + JWT COOKIE (no password, still secure):
 *     1. Comment out MODE A constructor + password beans below
 *     2. Uncomment MODE B constructor
 *     3. Switch AuthController to MODE B (see AuthController.java)
 *     4. DELETE: AppUserDetails.java, AppUserDetailsService.java
 *     Keep: JwtUtil, JwtCookieFilter, WebSocketConfig (all unchanged)
 *
 *   MODE C — BASIC AUTH (simplest, no JWT):
 *     1. Comment out JwtCookieFilter in filterChain()
 *     2. Uncomment .httpBasic(basic -> {})
 *     3. DELETE: JwtUtil, JwtCookieFilter, AuthController
 *     4. Remove jjwt-* from build.gradle, jwt.* from application.properties
 *     5. In Angular, add Authorization header manually
 *     6. In WebSocketConfig, remove HandshakeInterceptor
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // ════════════════════════════════════════════════════════════════════════
    // MODE A — USERNAME + PASSWORD (default)
    // Requires: AppUserDetailsService concrete subclass with @Service
    // ════════════════════════════════════════════════════════════════════════

    private final AppUserDetailsService userDetailsService;
    private final JwtCookieFilter jwtCookieFilter;

    public SecurityConfig(AppUserDetailsService userDetailsService,
                          JwtCookieFilter jwtCookieFilter) {
        this.userDetailsService = userDetailsService;
        this.jwtCookieFilter = jwtCookieFilter;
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

    // ════════════════════════════════════════════════════════════════════════
    // MODE B — NICKNAME ONLY (uncomment below, comment out MODE A above)
    // No AppUserDetailsService needed. JWT cookie still works.
    // DELETE: AppUserDetails.java, AppUserDetailsService.java
    // ════════════════════════════════════════════════════════════════════════

    // private final JwtCookieFilter jwtCookieFilter;
    //
    // public SecurityConfig(JwtCookieFilter jwtCookieFilter) {
    //     this.jwtCookieFilter = jwtCookieFilter;
    // }
    //
    // // No PasswordEncoder, AuthenticationManager, or DaoAuthenticationProvider needed

    // ════════════════════════════════════════════════════════════════════════
    // CORS + Filter Chain — same for all modes
    // ════════════════════════════════════════════════════════════════════════

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        // CRITICAL: must be true for cookies to be sent cross-origin
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        source.registerCorsConfiguration("/ws/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // ── JWT cookie filter — reads cookie, sets SecurityContext ──
            // Keep for MODE A and MODE B. Comment out for MODE C (Basic Auth).
            .addFilterBefore(jwtCookieFilter, UsernamePasswordAuthenticationFilter.class)

            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers("/ws/**").permitAll()
                .requestMatchers("/api/auth/**").permitAll()

                // OPTION 1 — permit everything (uncomment for exam simplicity):
                // .anyRequest().permitAll()

                // OPTION 2 — secure all other REST endpoints (default):
                .anyRequest().authenticated()
            );

            // ── MODE C: BASIC AUTH — uncomment this, comment out jwtCookieFilter above ──
            // .httpBasic(basic -> {});

        return http.build();
    }
}
