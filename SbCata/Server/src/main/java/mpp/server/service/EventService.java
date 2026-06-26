package mpp.server.service;

import mpp.server.service.dto.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Broadcasts events to all connected WebSocket clients on /topic/updates.
 *
 * Usage:
 *   eventService.broadcast(new Event<>(EventType.CREATED, dto));
 *   eventService.broadcast(new Event<>(EventType.DELETED, id.toString(), null));
 */
@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);

    private final SimpMessagingTemplate messagingTemplate;

    public EventService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcast(Event<?> event) {
        log.debug("Broadcasting event: type={}", event.getType());
        messagingTemplate.convertAndSend("/topic/updates", event);
    }

}
