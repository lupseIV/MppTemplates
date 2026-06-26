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
 * Spring Security — JWT HTTP-only cookie auth.
 *
 * MODE A (default) — username + password. Requires a concrete AppUserDetailsService subclass with @Service.
 * MODE B — nickname only. Comment out MODE A block, uncomment MODE B block, delete AppUserDetails + AppUserDetailsService.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // ═══ MODE A — USERNAME + PASSWORD (default) ═══

//    private final AppUserDetailsService userDetailsService;
//    private final JwtCookieFilter jwtCookieFilter;
//
//    public SecurityConfig(AppUserDetailsService userDetailsService,
//                          JwtCookieFilter jwtCookieFilter) {
//        this.userDetailsService = userDetailsService;
//        this.jwtCookieFilter = jwtCookieFilter;
//    }
//
//    @Bean
//    public PasswordEncoder passwordEncoder() {
//        return new BCryptPasswordEncoder();
//    }
//
//    @Bean
//    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
//        return config.getAuthenticationManager();
//    }
//
//    @Bean
//    public DaoAuthenticationProvider authenticationProvider() {
//        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
//        provider.setUserDetailsService(userDetailsService);
//        provider.setPasswordEncoder(passwordEncoder());
//        return provider;
//    }

    // ═══ MODE B — NICKNAME ONLY (uncomment below, comment out MODE A above) ═══
     private final JwtCookieFilter jwtCookieFilter;
     public SecurityConfig(JwtCookieFilter jwtCookieFilter) { this.jwtCookieFilter = jwtCookieFilter; }

    // ═══ CORS + Filter Chain ═══

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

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
            .addFilterBefore(jwtCookieFilter, UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/ws/**").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers("/api/games/*/history").permitAll()
                    .requestMatchers("/api/configs").permitAll()
                .anyRequest().authenticated()
            );
        return http.build();
    }
}
