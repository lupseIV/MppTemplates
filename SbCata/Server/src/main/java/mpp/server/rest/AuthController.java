package mpp.server.rest;

import jakarta.servlet.http.HttpServletResponse;
import mpp.server.security.JwtUtil;
import mpp.server.service.MainService;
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
 * Login / Logout via JWT HTTP-only cookies.
 *
 * MODE A (default) — username + password.
 * MODE B — nickname only: comment out MODE A, uncomment MODE B.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    // ═══ MODE A — USERNAME + PASSWORD ═══

//    private final AuthenticationManager authenticationManager;
//    private final JwtUtil jwtUtil;
//
//    public AuthController(AuthenticationManager authenticationManager, JwtUtil jwtUtil) {
//        this.authenticationManager = authenticationManager;
//        this.jwtUtil = jwtUtil;
//    }
//
//    @PostMapping("/login")
//    public ResponseEntity<?> login(@RequestBody Map<String, String> body,
//                                   HttpServletResponse response) {
//        String username = body.get("username");
//        String password = body.get("password");
//
//        if (username == null || password == null) {
//            return ResponseEntity.badRequest().body(Map.of("error", "Username and password are required"));
//        }
//
//        try {
//            authenticationManager.authenticate(
//                    new UsernamePasswordAuthenticationToken(username, password));
//        } catch (AuthenticationException e) {
//            return ResponseEntity.status(401).body(Map.of("error", "Invalid username or password"));
//        }
//
//        String token = jwtUtil.generateToken(username);
//        response.addCookie(jwtUtil.buildJwtCookie(token));
//        return ResponseEntity.ok(Map.of("username", username, "message", "Login successful"));
//    }

    // ═══ MODE B — NICKNAME ONLY (uncomment, comment out MODE A) ═══
     private final JwtUtil jwtUtil;
     private final MainService  mainService;
     public AuthController(JwtUtil jwtUtil, MainService mainService) { this.jwtUtil = jwtUtil;
         this.mainService = mainService;
     }

     @PostMapping("/login")
     public ResponseEntity<?> login(@RequestBody Map<String, String> body, HttpServletResponse response) {
         String username = body.get("username");
         String varsta = body.get("varsta");
         if (username == null || username.isBlank()) {
             return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
         }

         mainService.onPlayerConnected(username, Integer.valueOf(varsta));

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
