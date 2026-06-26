package mpp.server.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

/**
 * Handles STOMP messages sent by Angular clients to /app/*.
 *
 * ── JWT COOKIE AUTH ──────────────────────────────────────────────────────────
 *
 *   The username is available via Principal (set during WebSocket handshake from JWT cookie).
 *   No need to pass username in the payload — the server already knows who sent the message.
 *   You CAN still include it in the payload if your game logic needs it for clarity.
 *
 * ── HOW ANGULAR SENDS A MESSAGE ──────────────────────────────────────────────
 *
 *   this.wsService.send('action', { type: 'SUBMIT', value: '42' });
 *   // Arrives at @MessageMapping("action") below
 *   // Principal.getName() == the authenticated username from the JWT
 *
 * ── EXAM PATTERN ─────────────────────────────────────────────────────────────
 *
 *   Most exam subjects use a single "action" endpoint with a "type" field to
 *   distinguish different actions (JOIN, SUBMIT, MOVE, SKIP, etc.).
 *   Add one case per action type in the switch below.
 *   Inject your GameService subclass and delegate to its methods.
 */
@Controller
public class WebSocketController {

    private static final Logger log = LoggerFactory.getLogger(WebSocketController.class);

    private final SimpMessagingTemplate messagingTemplate;

    // TODO: inject your game service here
    // private final GameService gameService;

    public WebSocketController(SimpMessagingTemplate messagingTemplate
            // , GameService gameService
    ) {
        this.messagingTemplate = messagingTemplate;
        // this.gameService = gameService;
    }

    /**
     * Angular sends to /app/action → this method handles it.
     *
     * @param principal The authenticated user (from JWT cookie, set during handshake).
     *                  principal.getName() returns the username.
     * @param payload   The JSON body sent by Angular.
     *
     * Payload format (from Angular):
     *   { type: 'SUBMIT', value: '42' }
     *   { type: 'JOIN' }
     *   { type: 'MAKE_MOVE', position: 'A3' }
     */
    @MessageMapping("action")
    public void handleAction(Principal principal, @Payload Map<String, Object> payload) {
        String username = principal.getName(); // from JWT — no need to trust client-sent username
        String type     = (String) payload.get("type");
        log.info("WS action from {}: type={} payload={}", username, type, payload);

        switch (type) {
            case "JOIN" -> {
                // TODO: register player, start game if all joined
                // gameService.startGame(username);
                // sendToUser(username, "notify", gameService.buildGameStart(username));
                // sendToUser(username, "notify", gameService.buildClassament());
            }
            case "SUBMIT" -> {
                // TODO: process submission
                // String value = (String) payload.get("value");
                // gameService.processSubmit(username, value);
                // sendToUser(username, "notify", gameService.buildRoundResult(username));
                // if (gameService.isGameFinished(username)) {
                //     gameService.finalizeGame(username);
                //     sendToUser(username, "notify", gameService.buildGameEnd(username));
                //     broadcast("clasament", gameService.buildClassament());
                // }
            }
            case "MAKE_MOVE" -> {
                // TODO: process move (2-player games)
                // String position = (String) payload.get("position");
                // var result = gameService.processMove(username, position);
                // sendToUser(result.mover(), "notify", gameService.buildBoardUpdate(result, result.mover()));
                // sendToUser(result.opponent(), "notify", gameService.buildBoardUpdate(result, result.opponent()));
                // if (result.gameOver()) {
                //     broadcast("clasament", gameService.buildClassament());
                // }
            }
            case "ADD_SCORE" -> {
                // TODO: process jury score (role-based games)
                // String participant = (String) payload.get("participant");
                // int score = Integer.parseInt(payload.get("score").toString());
                // boolean allScored = gameService.addScore(username, participant, score);
                // broadcast("updates", gameService.buildParticipantUpdate(participant));
            }
            default -> log.warn("Unknown action type: {}", type);
        }
    }

    // ── Convenience helpers ──────────────────────────────────────────────────

    private void broadcast(String topic, Object payload) {
        messagingTemplate.convertAndSend("/topic/" + topic, payload);
    }

    private void sendToUser(String username, String queue, Object payload) {
        messagingTemplate.convertAndSendToUser(username, "/queue/" + queue, payload);
    }
}
