package mpp.server.rest;

import jakarta.servlet.http.HttpServletResponse;
import mpp.repository.PlayerRepository;
import mpp.server.security.JwtUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtUtil jwtUtil;
    private final PlayerRepository playerRepo;

    public AuthController(JwtUtil jwtUtil, PlayerRepository playerRepo) {
        this.jwtUtil = jwtUtil;
        this.playerRepo = playerRepo;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body, HttpServletResponse response) {
        String username = body.get("username");
        if (username == null || username.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
        }

        // Validate nickname against DB
        if (playerRepo.findByUsername(username).isEmpty()) {
            return ResponseEntity.status(401).body(Map.of("error", "Jucator necunoscut: " + username));
        }

        String token = jwtUtil.generateToken(username);
        response.addCookie(jwtUtil.buildJwtCookie(token));
        return ResponseEntity.ok(Map.of("username", username, "message", "Login successful"));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletResponse response) {
        response.addCookie(jwtUtil.buildClearCookie());
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }
}
