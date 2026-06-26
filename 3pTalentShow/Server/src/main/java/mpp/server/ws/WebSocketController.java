package mpp.server.ws;

import mpp.server.service.MainService;
import mpp.server.service.dto.ErrorEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

@Controller
public class WebSocketController {

    private static final Logger log = LoggerFactory.getLogger(WebSocketController.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final MainService mainService;

    public WebSocketController(SimpMessagingTemplate messagingTemplate,
                               MainService mainService) {
        this.messagingTemplate = messagingTemplate;
        this.mainService = mainService;
    }

    @MessageMapping("action")
    public void handleAction(Principal principal, @Payload Map<String, Object> payload) {
        String username = principal.getName();
        String type = (String) payload.get("type");
        log.info("WS action from {}: type={} payload={}", username, type, payload);

        switch (type) {
            case "ADD_SCORE" -> {
                Long participantId = Long.valueOf(payload.get("participantId").toString());
                int score = Integer.parseInt(payload.get("score").toString());

                try {
                    mainService.addGrade(username, participantId, score);
                    // broadcast is done inside mainService.addGrade
                } catch (IllegalStateException e) {
                    // Duplicate grade or already fully graded
                    sendToUser(username, "notify", ErrorEvent.of(e.getMessage()));
                } catch (IllegalArgumentException e) {
                    sendToUser(username, "notify", ErrorEvent.of(e.getMessage()));
                }
            }
            default -> log.warn("Unknown action type: {}", type);
        }
    }

    private void sendToUser(String username, String queue, Object payload) {
        messagingTemplate.convertAndSendToUser(username, "/queue/" + queue, payload);
    }
}
