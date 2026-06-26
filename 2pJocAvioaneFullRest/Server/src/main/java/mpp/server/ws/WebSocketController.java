package mpp.server.ws;

import mpp.server.service.GameService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.util.Map;

@Controller
public class WebSocketController {

    private static final Logger log = LoggerFactory.getLogger(WebSocketController.class);

    private final GameService gameService;

    public WebSocketController(GameService gameService) {
        this.gameService = gameService;
    }

    @MessageMapping("action")
    public void handleAction(@Payload Map<String, Object> payload) {
        String type     = (String) payload.get("type");
        String username = (String) payload.get("username");
        log.info("WS action from {}: type={}", username, type);

        switch (type) {
            case "SET_POSITION" -> {
                int row = ((Number) payload.get("row")).intValue();
                int col = ((Number) payload.get("col")).intValue();
                gameService.trySetPositionAndMatch(username, row, col);
            }
            case "GUESS" -> {
                int row = ((Number) payload.get("row")).intValue();
                int col = ((Number) payload.get("col")).intValue();
                gameService.processGuess(username, row, col);
            }
            default -> log.warn("Unknown action type: {}", type);
        }
    }
}
