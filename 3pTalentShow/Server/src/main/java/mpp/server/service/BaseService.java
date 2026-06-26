package mpp.server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/**
 * Base class for all game/domain services.
 * Provides WebSocket broadcasting helpers via SimpMessagingTemplate.
 *
 * ── HOW TO USE ────────────────────────────────────────────────────────────────
 *
 *   @Service
 *   public class GameService extends BaseService {
 *
 *       // Inject your repos + pass SimpMessagingTemplate to super()
 *       public GameService(SimpMessagingTemplate messaging, PlayerRepo playerRepo) {
 *           super(messaging);
 *           this.playerRepo = playerRepo;
 *       }
 *
 *       public void playerJoined(String username) {
 *           broadcast("players", Map.of("username", username, "status", "joined"));
 *       }
 *
 *       public void gameEnded(String winner) {
 *           broadcast("clasament", buildClassament());
 *           sendToUser(winner, "notify", Map.of("msg", "You won!"));
 *       }
 *   }
 *
 * ── ANGULAR SUBSCRIPTIONS ────────────────────────────────────────────────────
 *
 *   broadcast("players", data)       → Angular subscribes to /topic/players
 *   broadcast("clasament", data)     → Angular subscribes to /topic/clasament
 *   sendToUser(u, "notify", data)    → Angular subscribes to /user/queue/notify
 *
 * ── WHAT GETS SENT ───────────────────────────────────────────────────────────
 *   Any Java object — Spring auto-serializes to JSON via Jackson.
 *   Use Map<String,Object>, a DTO record, or any POJO with getters.
 */
public abstract class BaseService {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected final SimpMessagingTemplate messagingTemplate;

    protected BaseService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Broadcast a message to ALL clients subscribed to /topic/{topic}.
     * Use for updates that every connected user should see
     * (game state change, new player joined, clasament update, etc.)
     *
     * @param topic   the topic name, e.g. "clasament", "game-state", "players"
     * @param payload any serializable object — will be JSON in Angular
     */
    protected void broadcast(String topic, Object payload) {
        log.debug("Broadcasting to /topic/{}: {}", topic, payload);
        messagingTemplate.convertAndSend("/topic/" + topic, payload);
    }

    /**
     * Send a message to a SINGLE user's personal queue: /user/queue/{queue}.
     * The user's Angular client must subscribe to /user/queue/{queue}.
     *
     * Note: the username here must match the STOMP "login" header sent by Angular on connect.
     * If you don't use Spring Security with the WebSocket, see WebSocketConfig comments
     * for setting up a custom principal — or use a session map instead.
     *
     * @param username  the target user
     * @param queue     the queue name, e.g. "notify", "error", "result"
     * @param payload   any serializable object
     */
    protected void sendToUser(String username, String queue, Object payload) {
        log.debug("Sending to user {} /queue/{}: {}", username, queue, payload);
        messagingTemplate.convertAndSendToUser(username, "/queue/" + queue, payload);
    }
}
