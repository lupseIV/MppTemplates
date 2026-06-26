package mpp.server.config;

import mpp.server.security.JwtUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import jakarta.servlet.http.Cookie;
import java.security.Principal;
import java.util.Map;

/**
 * STOMP-over-WebSocket configuration with JWT cookie authentication.
 *
 * ── HOW IT WORKS ──────────────────────────────────────────────────────────────
 *
 *  1. Angular connects to http://localhost:8080/ws (via SockJS)
 *  2. The HandshakeInterceptor reads the "jwt" HTTP-only cookie from the request
 *  3. If the token is valid, the handshake proceeds and the username is set as Principal
 *  4. If invalid/missing, the handshake is rejected with 401
 *  5. The Principal enables convertAndSendToUser() to work correctly
 *
 *  Angular client connects to:  http://localhost:8080/ws  (via SockJS, cookie sent automatically)
 *
 *  Server PUSHES to Angular:
 *    /topic/updates       → broadcast to ALL subscribed clients
 *    /topic/clasament     → broadcast leaderboard updates
 *    /user/queue/notify   → send to a SPECIFIC user (matched by Principal from JWT)
 *
 *  Angular SENDS to server:
 *    /app/action          → handled by @MessageMapping("action") in WebSocketController
 *
 * ── SECURITY NOTE ─────────────────────────────────────────────────────────────
 *  The JWT cookie is validated during the HTTP handshake (before WebSocket upgrade).
 *  No STOMP "login" header needed — the cookie handles identity.
 *  setAllowedOrigins is restricted to localhost:4200 for security.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtUtil jwtUtil;

    public WebSocketConfig(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // In-memory broker handles /topic/* (broadcast) and /queue/* (user-specific)
        config.enableSimpleBroker("/topic", "/queue");

        // Angular sends messages to /app/... → handled by @MessageMapping methods
        config.setApplicationDestinationPrefixes("/app");

        // Required for convertAndSendToUser() — turns /user/queue/x into /queue/x-user{id}
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins("http://localhost:4200")
                // ── JWT cookie validation on handshake ──
                .addInterceptors(new HandshakeInterceptor() {
                    @Override
                    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
                        if (request instanceof ServletServerHttpRequest servletRequest) {
                            Cookie[] cookies = servletRequest.getServletRequest().getCookies();
                            String token = jwtUtil.extractTokenFromCookies(cookies);
                            if (token != null && jwtUtil.isTokenValid(token)) {
                                // Store username in attributes — used by DefaultHandshakeHandler below
                                String username = jwtUtil.extractUsername(token);
                                attributes.put("username", username);
                                return true;
                            }
                        }
                        response.setStatusCode(HttpStatus.UNAUTHORIZED);
                        return false;
                    }

                    @Override
                    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                               WebSocketHandler wsHandler, Exception exception) {
                        // no-op
                    }
                })
                // ── Set Principal from JWT username — enables convertAndSendToUser() ──
                .setHandshakeHandler(new DefaultHandshakeHandler() {
                    @Override
                    protected Principal determineUser(ServerHttpRequest request,
                                                     WebSocketHandler wsHandler,
                                                     Map<String, Object> attributes) {
                        String username = (String) attributes.get("username");
                        // Return a simple Principal — Spring uses getName() for user destination routing
                        return username != null ? () -> username : null;
                    }
                })
                // SockJS fallback for browsers that don't support native WebSocket
                .withSockJS();
    }
}
