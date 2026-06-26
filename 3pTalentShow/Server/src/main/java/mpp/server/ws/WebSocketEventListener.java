package mpp.server.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Listens to WebSocket connect/disconnect events.
 *
 * ── JWT COOKIE AUTH ──────────────────────────────────────────────────────────
 *
 *   With JWT cookie authentication, the username is available from the Principal
 *   set during the WebSocket handshake (via DefaultHandshakeHandler in WebSocketConfig).
 *
 *   On connect:  sha.getUser().getName() returns the JWT username
 *   On disconnect: sha.getUser().getName() also works (Spring preserves the Principal)
 *
 *   No need for STOMP "login" header or session-to-username maps.
 *
 * Use this to:
 *  - Track which users are currently connected
 *  - Trigger game cleanup when a player disconnects
 *  - Broadcast updated player lists on connect/disconnect
 */
@Component
public class WebSocketEventListener {

    private static final Logger log = LoggerFactory.getLogger(WebSocketEventListener.class);

    // TODO: inject your game service here to update state on connect/disconnect
    // private final GameService gameService;
    // public WebSocketEventListener(GameService gameService) { this.gameService = gameService; }

    @EventListener
    public void handleConnect(SessionConnectedEvent event) {
        StompHeaderAccessor sha = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = sha.getSessionId();
        // Principal is set by DefaultHandshakeHandler from the JWT cookie
        String username = sha.getUser() != null ? sha.getUser().getName() : "unknown";
        log.info("WebSocket connected: username={} sessionId={}", username, sessionId);

        // TODO: register user in your service, e.g.:
        // gameService.onPlayerConnected(username, sessionId);
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor sha = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = sha.getSessionId();
        String username = sha.getUser() != null ? sha.getUser().getName() : "unknown";
        log.info("WebSocket disconnected: username={} sessionId={}", username, sessionId);

        // TODO: clean up state, e.g.:
        // gameService.onPlayerDisconnected(username);
    }
}
