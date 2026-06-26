package mpp.server.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT utility — generates, validates, and extracts tokens.
 * Tokens are stored in HTTP-only cookies, so the frontend never touches them.
 *
 * ── COOKIE FLOW ──────────────────────────────────────────────────────────────
 *   1. Angular POSTs /api/auth/login with {username, password}
 *   2. AuthController validates credentials, calls generateToken(username)
 *   3. AuthController sets Set-Cookie: jwt=<token>; HttpOnly; Path=/; SameSite=Lax
 *   4. Browser attaches the cookie to every subsequent request automatically
 *   5. JwtCookieFilter reads cookie → validates → sets SecurityContext
 *   6. WebSocketConfig HandshakeInterceptor reads cookie → validates → allows handshake
 */
@Component
public class JwtUtil {

    public static final String COOKIE_NAME = "jwt";

    private final SecretKey key;
    private final long expirationMs;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /** Generate a signed JWT for the given username. */
    public String generateToken(String username) {
        Date now = new Date();
        return Jwts.builder()
                .subject(username)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    /** Extract the username (subject) from a valid token. Returns null if invalid/expired. */
    public String extractUsername(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getSubject();
        } catch (Exception e) {
            return null;
        }
    }

    /** Check if a token is structurally valid and not expired. */
    public boolean isTokenValid(String token) {
        return extractUsername(token) != null;
    }

    /**
     * Extract the JWT token value from an array of cookies.
     * Returns null if no "jwt" cookie is present.
     */
    public String extractTokenFromCookies(Cookie[] cookies) {
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (COOKIE_NAME.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }

    /** Build an HTTP-only cookie containing the JWT. */
    public Cookie buildJwtCookie(String token) {
        Cookie cookie = new Cookie(COOKIE_NAME, token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge((int) (expirationMs / 1000));
        // SameSite=Lax is the browser default — sufficient for same-site dev
        // For cross-origin (different ports count as same-site), this works fine
        return cookie;
    }

    /** Build a cookie that clears the JWT (for logout). */
    public Cookie buildClearCookie() {
        Cookie cookie = new Cookie(COOKIE_NAME, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0); // expires immediately
        return cookie;
    }
}
