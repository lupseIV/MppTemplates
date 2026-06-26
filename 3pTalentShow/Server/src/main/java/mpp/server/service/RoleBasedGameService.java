package mpp.server.service;

import mpp.repository.ParticipantRepository;
import mpp.server.service.dto.ParticipantDto;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
// import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: ROLE-BASED MULTI-USER (WebSocket / STOMP version)
 * Subject clue: "juriul este format din N membri", "corectori", "puncte de control"
 * Examples: Talent show, Ski-jumping jury, Correctors/evaluators
 *
 * Flow (in WebSocketController.handleAction):
 *  JOIN       → look up role → sendToUser(u, "notify", buildLoginResponse(u))
 *  ADD_SCORE  → addScore()   → broadcast("updates", buildParticipantUpdate(participant))
 *             → if all scored: broadcast("updates", buildParticipantUpdate(participant))
 *
 * NOTE: no "game end" — users stay connected. Clasament is the participant list.
 *
 * TO ACTIVATE: uncomment @Service below (only ONE subclass should have @Service active)
 */
// @Service
public class RoleBasedGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final UserRepo        userRepo;
     private final ParticipantRepository participantRepo;
    // private final ScoreRepo       scoreRepo;
    //
    // public RoleBasedGameService(SimpMessagingTemplate messaging,
    //                             UserRepo userRepo, ParticipantRepo participantRepo,
    //                             ScoreRepo scoreRepo) {
    //     super(messaging);
    //     this.userRepo        = userRepo;
    //     this.participantRepo = participantRepo;
    //     this.scoreRepo       = scoreRepo;
    // }


    public RoleBasedGameService(SimpMessagingTemplate messagingTemplate, ParticipantRepository participantRepo) {
        super(messagingTemplate);
        this.participantRepo = participantRepo;
    }

    // ── In-memory state ───────────────────────────────────────────────────────
    private final Map<String, String> userRoles = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Integer>> participantScores = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Login / initial state
    // ════════════════════════════════════════════════════════════════════════

    public String getRole(String username) {
        // TODO: return userRepo.findByUsername(username).orElseThrow().getRole();
        return userRoles.getOrDefault(username, "UNKNOWN");
    }

    /**
     * LOGIN response — includes role and current participant list.
     */
    public List<ParticipantDto> getParticipantsDto() {
        // TODO: load participants from DB
        return participantRepo.findAll().stream()
            .map(ParticipantDto::fromEntity)
            .toList();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Role actions
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Records a jury score. Returns true when ALL members have scored this participant.
     */
    public boolean addScore(String memberUsername, String participantName, int score) {
        log.info("{} adding score {} for {}", memberUsername, score, participantName);
        participantScores
                .computeIfAbsent(participantName, k -> new ConcurrentHashMap<>())
                .put(memberUsername, score);
        // TODO: persist to DB
        return participantScores.get(participantName).size() == playerCount;
    }

    public String getParticipantStatus(String participantName) {
        Map<String, Integer> scores = participantScores.getOrDefault(participantName, Map.of());
        if (scores.isEmpty()) return "NO RESULTS";
        if (scores.size() < playerCount) return "PENDING";
        int total = scores.values().stream().mapToInt(Integer::intValue).sum();
        return "Finished-" + total;
    }

    public int getParticipantTotal(String participantName) {
        Map<String, Integer> scores = participantScores.getOrDefault(participantName, Map.of());
        if (scores.size() < playerCount) return 0;
        return scores.values().stream().mapToInt(Integer::intValue).sum();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    public Map<String, Object> buildParticipantUpdate(String participantName) {
        return Map.of(
                "type", "PARTICIPANT_UPDATE",
                "participant", participantName,
                "status", getParticipantStatus(participantName),
                "total", getParticipantTotal(participantName)
        );
    }

    public Map<String, Object> buildDuplicateScoreError(String participantName) {
        return Map.of(
                "type", "ERROR",
                "message", "You already submitted a score for " + participantName
        );
    }

    @Override
    protected int getScore(String username) {
        return participantScores.values().stream()
                .mapToInt(m -> m.getOrDefault(username, 0))
                .sum();
    }
}
