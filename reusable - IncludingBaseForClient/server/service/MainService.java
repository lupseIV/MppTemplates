package mpp.server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Main business logic service — implement per exam subject.
 *
 * Inject your repositories here and add methods for your domain operations.
 * Use EventService to broadcast updates after mutations.
 *
 * Example:
 *   @Service
 *   public class MainService {
 *       private final ParticipantRepo participantRepo;
 *       private final EventService eventService;
 *
 *       public MainService(ParticipantRepo participantRepo, EventService eventService) {
 *           this.participantRepo = participantRepo;
 *           this.eventService = eventService;
 *       }
 *
 *       public ParticipantDto addParticipant(CreateParticipantDto dto) {
 *           Participant p = new Participant();
 *           p.setName(dto.name());
 *           participantRepo.save(p);
 *           ParticipantDto result = ParticipantDto.fromEntity(p);
 *           eventService.broadcast(new Event<>(EventType.CREATED, result));
 *           return result;
 *       }
 *   }
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final EventService eventService;

    public MainService(EventService eventService) {
        this.eventService = eventService;
    }

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    // TODO: inject repos, add business methods
}
