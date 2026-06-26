package mpp.server.rest;

import jakarta.servlet.http.HttpServletResponse;
import mpp.server.security.JwtUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Authentication controller — login and logout via JWT HTTP-only cookies.
 *
 * ── TWO MODES ────────────────────────────────────────────────────────────────
 *
 *   MODE A — USERNAME + PASSWORD (default):
 *     Uses AuthenticationManager + DaoAuthenticationProvider.
 *     Requires: AppUserDetailsService, AppUserDetails, PlayerUserDetailsService.
 *     Angular: this.http.post('/api/auth/login', { username, password }, { withCredentials: true })
 *
 *   MODE B — NICKNAME ONLY (no password):
 *     Comment out MODE A constructor + login method.
 *     Uncomment MODE B constructor + login method.
 *     Delete: AppUserDetails.java, AppUserDetailsService.java.
 *     Remove DaoAuthenticationProvider + AuthenticationManager + PasswordEncoder from SecurityConfig.
 *     Angular: this.http.post('/api/auth/login', { username }, { withCredentials: true })
 *
 *   In both modes, the JWT cookie flow is identical — browser handles everything.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController extends BaseRestController {

    // ════════════════════════════════════════════════════════════════════════
    // MODE A — USERNAME + PASSWORD (default)
    // ════════════════════════════════════════════════════════════════════════

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public AuthController(AuthenticationManager authenticationManager, JwtUtil jwtUtil) {
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
    }

    /**
     * POST /api/auth/login
     * Body: { "username": "alice", "password": "pass123" }
     * Response: 200 + Set-Cookie: jwt=...; HttpOnly; Path=/
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body,
                                   HttpServletResponse response) {
        String username = body.get("username");
        String password = body.get("password");

        if (username == null || password == null) {
            return badRequest("Username and password are required");
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );
        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "Invalid username or password"
            ));
        }

        String token = jwtUtil.generateToken(username);
        response.addCookie(jwtUtil.buildJwtCookie(token));

        return ok(Map.of("username", username, "message", "Login successful"));
    }

    // ════════════════════════════════════════════════════════════════════════
    // MODE B — NICKNAME ONLY (uncomment below, comment out MODE A above)
    // ════════════════════════════════════════════════════════════════════════

    // private final JwtUtil jwtUtil;
    //
    // // Optional: inject your player/user repo to validate nickname exists
    // // private final PlayerRepo playerRepo;
    //
    // public AuthController(JwtUtil jwtUtil /*, PlayerRepo playerRepo */) {
    //     this.jwtUtil = jwtUtil;
    //     // this.playerRepo = playerRepo;
    // }
    //
    // /**
    //  * POST /api/auth/login
    //  * Body: { "username": "alice" }
    //  * Response: 200 + Set-Cookie: jwt=...; HttpOnly; Path=/
    //  */
    // @PostMapping("/login")
    // public ResponseEntity<?> login(@RequestBody Map<String, String> body,
    //                                HttpServletResponse response) {
    //     String username = body.get("username");
    //     if (username == null || username.isBlank()) {
    //         return badRequest("Username is required");
    //     }
    //
    //     // Optional: check if username exists in DB
    //     // playerRepo.findByUsername(username)
    //     //     .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));
    //
    //     String token = jwtUtil.generateToken(username);
    //     response.addCookie(jwtUtil.buildJwtCookie(token));
    //     return ok(Map.of("username", username, "message", "Login successful"));
    // }

    // ════════════════════════════════════════════════════════════════════════
    // LOGOUT — works the same in both modes
    // ════════════════════════════════════════════════════════════════════════

    /**
     * POST /api/auth/logout
     * Clears the JWT cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletResponse response) {
        response.addCookie(jwtUtil.buildClearCookie());
        return ok(Map.of("message", "Logged out"));
    }
}
