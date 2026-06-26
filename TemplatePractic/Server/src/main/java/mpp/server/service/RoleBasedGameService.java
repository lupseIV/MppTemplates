package mpp.server.service;

import mpp.network.proto.ServerResponse;
// import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game type: ROLE-BASED MULTI-USER
 * Subject clue: "juriul este format din N membri", "fiecare membru este responsabil de",
 *               "corectori", "puncte de control"
 * Examples: Talent show (3 jury members), Ski-jumping jury, Ice-skating jury,
 *           Correctors/evaluators, Scout control points
 *
 * Flow:
 *  subscribe()  → register → look up user's role → push role-specific LOGIN_OK view
 *  sendAction() → process role action (add score, mark passing, etc.)
 *               → broadcast PARTICIPANT_UPDATE to ALL connected users (each redraws their view)
 *               → when all roles have acted on a participant: broadcast final status update
 *
 * NOTE: there is no "game end" in the traditional sense — users stay connected until logout.
 *       The clasament/ranking is implicit in the participant list status.
 *       If the subject does have a REST clasament, call buildClassamentResponse() from REST, not gRPC.
 *
 * TO ACTIVATE: uncomment @Service below (and make sure no other subclass has @Service active)
 */
// @Service
public class RoleBasedGameService extends GameService {

    // ── Inject repos ─────────────────────────────────────────────────────────
    // private final UserRepo        userRepo;
    // private final ParticipantRepo participantRepo;
    // private final ScoreRepo       scoreRepo;
    //
    // public RoleBasedGameService(UserRepo userRepo, ParticipantRepo participantRepo,
    //                             ScoreRepo scoreRepo) {
    //     this.userRepo        = userRepo;
    //     this.participantRepo = participantRepo;
    //     this.scoreRepo       = scoreRepo;
    // }

    // ── In-memory state ───────────────────────────────────────────────────────
    /** username → their role (e.g. "TECHNICAL", "ARTISTIC", "LENGTH") */
    private final Map<String, String> userRoles = new ConcurrentHashMap<>();

    /** participantName → scores submitted by each role member so far */
    private final Map<String, Map<String, Integer>> participantScores = new ConcurrentHashMap<>();

    // ════════════════════════════════════════════════════════════════════════
    // Login / initial state
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Returns the role for the logged-in user.
     * Called from ServiceImpl.subscribe() to build the role-specific LOGIN_OK response.
     */
    public String getRole(String username) {
        // TODO: look up role from DB:
        // return userRepo.findByUsername(username).orElseThrow().getRole();
        return userRoles.getOrDefault(username, "UNKNOWN");
    }

    /**
     * LOGIN_OK — pushed to this user right after registering their observer.
     * Includes their role and the current participant list with status.
     *
     * Payload format:
     *   payload[0] = role (e.g. "TECHNICAL")
     *   payload[1..n] = "participantName|status|total" per participant
     *
     * Status examples: "NO RESULTS", "PENDING", "Finished-42"
     */
    public ServerResponse buildLoginResponse(String username) {
        String role = getRole(username);
        ServerResponse.Builder b = ServerResponse.newBuilder()
                .setType("LOGIN_OK")
                .addPayload(role);
        // TODO: load participants from DB and append:
        // for (Participant p : participantRepo.findAll()) {
        //     b.addPayload(p.getName() + "|" + p.getStatus() + "|" + p.getTotal());
        // }
        return b.build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Role actions
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Records a score submitted by a jury member for a participant.
     * Returns true when ALL required members have scored this participant
     * (i.e. status should change from PENDING → Finished).
     *
     * @param memberUsername the jury member adding the score
     * @param participantName the participant being scored
     * @param score           the score value
     */
    public boolean addScore(String memberUsername, String participantName, int score) {
        log.info("{} adding score {} for {}", memberUsername, score, participantName);
        participantScores
                .computeIfAbsent(participantName, k -> new ConcurrentHashMap<>())
                .put(memberUsername, score);
        // TODO: persist to DB:
        // Score s = new Score();
        // s.setMember(memberUsername);
        // s.setParticipant(participantName);
        // s.setScore(score);
        // scoreRepo.save(s);

        // Return true when all required members have scored
        return participantScores.get(participantName).size() == playerCount;
        // playerCount is reused here as "number of jury members" — set game.player-count=3
    }

    /**
     * Computes the current status string for a participant.
     * Override the logic to match the exact subject wording.
     *
     * Examples:
     *   0 scores     → "NO RESULTS"
     *   1-2 scores   → "PENDING"
     *   all scored   → "Finished-<total>"   or the total as a number
     */
    public String getParticipantStatus(String participantName) {
        Map<String, Integer> scores = participantScores.getOrDefault(participantName, Map.of());
        if (scores.isEmpty()) return "NO RESULTS";
        if (scores.size() < playerCount) return "PENDING";
        int total = scores.values().stream().mapToInt(Integer::intValue).sum();
        return "Finished-" + total;
        // TODO: adjust wording to match subject (e.g. "First Jump - X" for ski-jumping)
    }

    /**
     * Returns the total score for a participant (sum of all jury members' scores).
     * Returns 0 if not all members have submitted yet.
     */
    public int getParticipantTotal(String participantName) {
        Map<String, Integer> scores = participantScores.getOrDefault(participantName, Map.of());
        if (scores.size() < playerCount) return 0;
        return scores.values().stream().mapToInt(Integer::intValue).sum();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Response builders
    // ════════════════════════════════════════════════════════════════════════

    /**
     * PARTICIPANT_UPDATE — broadcast to ALL connected users after any score is added.
     * Every client redraws their view of this participant based on role-specific logic.
     *
     * payload[0] = "participantName|status|total"
     */
    public ServerResponse buildParticipantUpdate(String participantName) {
        return ServerResponse.newBuilder()
                .setType("PARTICIPANT_UPDATE")
                .addPayload(participantName
                        + "|" + getParticipantStatus(participantName)
                        + "|" + getParticipantTotal(participantName))
                // TODO: add extra fields needed by the subject (e.g. score difference for correctors)
                .build();
    }

    /**
     * ERROR — sent to a single user when they try to add a score they already added.
     */
    public ServerResponse buildDuplicateScoreError(String participantName) {
        return ServerResponse.newBuilder()
                .setType("ERROR")
                .addPayload("You already submitted a score for " + participantName)
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Base class implementation
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Role-based subjects don't have per-user scores in the classic sense.
     * Returns the total the user has contributed across all participants.
     */
    @Override
    protected int getScore(String username) {
        return participantScores.values().stream()
                .mapToInt(m -> m.getOrDefault(username, 0))
                .sum();
    }
}
