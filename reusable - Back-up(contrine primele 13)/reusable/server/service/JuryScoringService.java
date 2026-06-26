package mpp.server.service;

import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Jury scoring service.
 *
 * Supports TWO modes via the `checkpointMode` flag:
 *
 * ── SCORING MODE (default, checkpointMode = false) ──────────────
 *   Multiple jury members independently score participants with
 *   numeric values. Status auto-updates when all jury members score.
 *   Supports aggregation (SUM/AVERAGE) and difference checking.
 *
 *   Use for: ice-skating, ski-jumping, talent show, exam correction
 *   — any subject where jury members give numeric scores.
 *
 *   Config examples:
 *     Ice-skating:  statusFlow=[NO_PRESENTATION, PRESENTING, FINISHED],
 *                   juryCount=3, aggregation=SUM, maxRounds=1
 *     Ski-jumping:  statusFlow=[NO_JUMPS, FIRST_JUMP, FINISHED],
 *                   juryCount=3, aggregation=SUM, maxRounds=2
 *     Corector:     statusFlow=[PENDING, GRADED],
 *                   juryCount=2, aggregation=AVERAGE, differenceCheck=true
 *     Talent show:  statusFlow=[NO RESULTS, PENDING, FINISHED],
 *                   juryCount=3, aggregation=SUM, maxRounds=1
 *
 * ── CHECKPOINT MODE (checkpointMode = true) ─────────────────────
 *   A single person at each checkpoint marks a participant's passage.
 *   No numeric score — just "passed through here at this time".
 *   markPassage() advances the participant to the next checkpoint.
 *   Each checkpoint person only sees participants relevant to them.
 *
 *   Use for: cercetasi (scouts race with checkpoints), any subject
 *   where participants move through stages and observers mark passage.
 *
 *   Config example:
 *     Cercetasi: statusFlow=[START, CHECKPOINT_1, CHECKPOINT_2, CHECKPOINT_3, FINISHED],
 *                checkpointMode=true, juryCount=1 (1 person per checkpoint)
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - Status lifecycle: change statusFlow list.
 *   - juryCount: 3 for ice-skating, 2 for corector, 1 for checkpoints.
 *   - Aggregation: SUM (default) or AVERAGE.
 *   - Difference check: enable for corector.
 *   - maxRoundsPerParticipant: 2 for ski-jumping, 1 for most.
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class JuryScoringService {

    private static final Logger log = LoggerFactory.getLogger(JuryScoringService.class);

    private final EventService eventService;
    // TODO: inject repos for DB persistence

    /** Active scoring sessions */
    private final Map<Long, ScoringSession> sessions = new ConcurrentHashMap<>();

    public JuryScoringService(EventService eventService) {
        this.eventService = eventService;
    }

    // ── Configuration ───────────────────────────────────────────────────

    public enum AggregationType { SUM, AVERAGE }

    // ── Session state ───────────────────────────────────────────────────

    public static class ScoringSession {
        public Long sessionId;
        public int juryCount;
        public List<String> juryMembers = new ArrayList<>();
        public List<ParticipantState> participants = new ArrayList<>();
        public List<String> statusFlow;           // e.g. ["NO_PRESENTATION", "PRESENTING", "FINISHED"]
        public AggregationType aggregation = AggregationType.SUM;
        public int maxRoundsPerParticipant = 1;   // 2 for ski-jumping
        public boolean enableDifferenceCheck = false;  // true for corector
        public double maxAllowedDifference = 1.0;     // for corector

        /**
         * FALSE (default) = scoring mode: jury members give numeric scores.
         * TRUE = checkpoint mode: single person marks passage, no numeric score.
         *   Used for cercetasi (scouts), relay races, checkpoint-based subjects.
         */
        public boolean checkpointMode = false;
    }

    public static class ParticipantState {
        public Long id;
        public String name;
        public String status;                          // current status from statusFlow
        public int currentRound = 0;                   // how many rounds/jumps completed
        /** Scores per round: roundNumber → (juryAlias → score) */
        public Map<Integer, Map<String, Double>> scores = new LinkedHashMap<>();
        /** Aggregated total per round */
        public Map<Integer, Double> roundTotals = new LinkedHashMap<>();
        /** Overall total across all rounds */
        public Double totalScore = null;
        /** Checkpoint timestamps: statusName → time string (checkpoint mode only) */
        public Map<String, String> passageTimes = new LinkedHashMap<>();

        public ParticipantState(Long id, String name, String initialStatus) {
            this.id = id;
            this.name = name;
            this.status = initialStatus;
        }
    }

    // ── Initialize ──────────────────────────────────────────────────────

    /**
     * Create a scoring session.
     *
     * @param sessionId    unique ID (can be a game ID)
     * @param juryCount    how many jury members (e.g. 3)
     * @param juryMembers  list of jury aliases
     * @param participants list of participant names
     * @param statusFlow   ordered status names, e.g. ["NO_PRESENTATION", "PRESENTING", "FINISHED"]
     * @param aggregation  SUM or AVERAGE
     * @param maxRounds    rounds per participant (1 for most, 2 for ski-jumping)
     */
    public ScoringSession initSession(Long sessionId, int juryCount,
                                      List<String> juryMembers,
                                      List<ParticipantInit> participants,
                                      List<String> statusFlow,
                                      AggregationType aggregation,
                                      int maxRounds) {
        ScoringSession session = new ScoringSession();
        session.sessionId = sessionId;
        session.juryCount = juryCount;
        session.juryMembers = new ArrayList<>(juryMembers);
        session.statusFlow = new ArrayList<>(statusFlow);
        session.aggregation = aggregation;
        session.maxRoundsPerParticipant = maxRounds;

        String initialStatus = statusFlow.get(0);
        for (ParticipantInit p : participants) {
            session.participants.add(new ParticipantState(p.id(), p.name(), initialStatus));
        }

        sessions.put(sessionId, session);
        log.info("Scoring session created: id={}, jury={}, participants={}",
                sessionId, juryCount, participants.size());
        return session;
    }

    public record ParticipantInit(Long id, String name) {}

    /**
     * Enable difference checking (for corector-type subjects).
     */
    public void enableDifferenceCheck(Long sessionId, double maxDifference) {
        ScoringSession session = getSession(sessionId);
        session.enableDifferenceCheck = true;
        session.maxAllowedDifference = maxDifference;
    }

    /**
     * Enable checkpoint mode (for cercetasi-type subjects).
     * In this mode, use markPassage() instead of submitScore().
     */
    public void enableCheckpointMode(Long sessionId) {
        ScoringSession session = getSession(sessionId);
        session.checkpointMode = true;
    }

    // ── Checkpoint mode: mark passage ───────────────────────────────────

    /**
     * Mark that a participant has passed through the current checkpoint.
     * CHECKPOINT MODE ONLY.
     *
     * Advances the participant's status to the next in the flow and records
     * the passage time. The participant disappears from this checkpoint's
     * list and appears at the next checkpoint's list.
     *
     * @param sessionId     the session
     * @param participantId participant passing through
     * @param markedBy      alias of the checkpoint person
     * @param time          passage time as string (e.g. "14:32")
     * @return updated ParticipantState
     */
    public ParticipantState markPassage(Long sessionId, Long participantId,
                                        String markedBy, String time) {
        ScoringSession session = getSession(sessionId);
        if (!session.checkpointMode) {
            throw new RuntimeException("markPassage() only available in checkpoint mode. Use submitScore() for scoring.");
        }

        ParticipantState participant = getParticipant(session, participantId);

        String finalStatus = session.statusFlow.get(session.statusFlow.size() - 1);
        if (participant.status.equals(finalStatus)) {
            throw new RuntimeException("Participant already finished: " + participant.name);
        }

        // Record passage time at current status
        participant.passageTimes.put(participant.status, time);

        // Advance to next status in flow
        int currentIdx = session.statusFlow.indexOf(participant.status);
        String nextStatus = session.statusFlow.get(currentIdx + 1);
        participant.status = nextStatus;

        // Broadcast update
        eventService.broadcast(new Event<>(EventType.PARTICIPANT_STATUS_CHANGED,
                Map.of("participantId", participantId,
                        "name", participant.name,
                        "newStatus", nextStatus,
                        "passageTime", time,
                        "markedBy", markedBy)));

        log.info("Passage marked: participant={}, checkpoint={}, time={}, nextStatus={}",
                participant.name, markedBy, time, nextStatus);
        return participant;
    }

    /**
     * Get participants currently at a specific checkpoint (checkpoint mode).
     * Returns participants whose current status matches the checkpoint status.
     *
     * For checkpoint 0 (start): returns all participants with their last
     * checkpoint time. For other checkpoints: returns participants who have
     * passed the previous checkpoint but not this one yet.
     */
    public List<ParticipantState> getParticipantsAtCheckpoint(Long sessionId, String checkpointStatus) {
        ScoringSession session = getSession(sessionId);
        return session.participants.stream()
                .filter(p -> checkpointStatus.equals(p.status))
                .collect(Collectors.toList());
    }

    // ── Change participant status ───────────────────────────────────────

    /**
     * Advance a participant's status to the next in the flow.
     * E.g. NO_PRESENTATION → PRESENTING.
     * Only allowed if participant is in a "changeable" status (not final).
     */
    public ParticipantState changeStatus(Long sessionId, Long participantId, String newStatus) {
        ScoringSession session = getSession(sessionId);
        ParticipantState participant = getParticipant(session, participantId);

        String finalStatus = session.statusFlow.get(session.statusFlow.size() - 1);
        if (participant.status.equals(finalStatus)) {
            throw new RuntimeException("Participant already in final status: " + finalStatus);
        }

        if (!session.statusFlow.contains(newStatus)) {
            throw new RuntimeException("Invalid status: " + newStatus
                    + ". Valid: " + session.statusFlow);
        }

        participant.status = newStatus;

        eventService.broadcast(new Event<>(EventType.PARTICIPANT_STATUS_CHANGED,
                Map.of("participantId", participantId,
                        "name", participant.name,
                        "newStatus", newStatus)));

        log.info("Status changed: participant={}, newStatus={}", participant.name, newStatus);
        return participant;
    }

    // ── Submit score ────────────────────────────────────────────────────

    /**
     * A jury member submits a score for a participant.
     * When all jury members have scored for a round, auto-advances status.
     *
     * @param sessionId     the session
     * @param participantId participant being scored
     * @param juryAlias     which jury member is scoring
     * @param score         the score value
     * @return updated ParticipantState
     */
    public ParticipantState submitScore(Long sessionId, Long participantId,
                                        String juryAlias, double score) {
        ScoringSession session = getSession(sessionId);
        ParticipantState participant = getParticipant(session, participantId);

        if (!session.juryMembers.contains(juryAlias)) {
            throw new RuntimeException("Unknown jury member: " + juryAlias);
        }

        // Determine which round we're scoring
        int scoringRound = participant.currentRound + 1;
        if (scoringRound > session.maxRoundsPerParticipant) {
            throw new RuntimeException("All rounds already scored for: " + participant.name);
        }

        // Check for duplicate scoring
        Map<String, Double> roundScores = participant.scores
                .computeIfAbsent(scoringRound, k -> new LinkedHashMap<>());
        if (roundScores.containsKey(juryAlias)) {
            throw new RuntimeException("Jury member " + juryAlias
                    + " already scored participant " + participant.name + " for round " + scoringRound);
        }

        // Record score
        roundScores.put(juryAlias, score);

        // Check if all jury members scored this round
        Double roundTotal = null;
        String newStatus = null;

        if (roundScores.size() >= session.juryCount) {
            // All jury scored → compute aggregate
            roundTotal = aggregate(roundScores.values(), session.aggregation);
            participant.roundTotals.put(scoringRound, roundTotal);
            participant.currentRound = scoringRound;

            // Compute overall total
            participant.totalScore = participant.roundTotals.values().stream()
                    .mapToDouble(Double::doubleValue).sum();

            // Auto-advance status
            newStatus = computeNewStatus(session, participant);
            participant.status = newStatus;
        }

        // Build broadcast data
        String differenceResult = null;
        if (session.enableDifferenceCheck && roundScores.size() >= session.juryCount) {
            double diff = computeDifference(roundScores.values());
            differenceResult = diff <= session.maxAllowedDifference ? "OK" : "RECORECTARE";
        }

        eventService.broadcast(new Event<>(EventType.SCORE_SUBMITTED,
                new ScoreSubmittedEvent(sessionId, participantId, participant.name,
                        juryAlias, score, participant.totalScore, participant.status)));

        // If difference check is relevant, broadcast extra info
        if (differenceResult != null) {
            eventService.broadcast(new Event<>(EventType.UPDATED,
                    Map.of("participantId", participantId,
                            "differenceResult", differenceResult,
                            "scores", roundScores,
                            "roundTotal", roundTotal)));
        }

        return participant;
    }

    // ── Query ───────────────────────────────────────────────────────────

    /**
     * Get all participants, optionally filtered by status.
     */
    public List<ParticipantState> getParticipants(Long sessionId, String statusFilter) {
        ScoringSession session = getSession(sessionId);
        if (statusFilter == null || statusFilter.isEmpty()) {
            return List.copyOf(session.participants);
        }
        return session.participants.stream()
                .filter(p -> statusFilter.equals(p.status))
                .collect(Collectors.toList());
    }

    /**
     * Get participants needing re-evaluation (for corector: RECORECTARE status).
     */
    public List<ParticipantState> getParticipantsNeedingReview(Long sessionId) {
        // Adapt: for corector, check if difference > maxAllowed
        ScoringSession session = getSession(sessionId);
        if (!session.enableDifferenceCheck) return List.of();

        return session.participants.stream()
                .filter(p -> {
                    for (Map<String, Double> roundScores : p.scores.values()) {
                        if (roundScores.size() >= session.juryCount) {
                            double diff = computeDifference(roundScores.values());
                            if (diff > session.maxAllowedDifference) return true;
                        }
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    public ScoringSession getSession(Long sessionId) {
        ScoringSession session = sessions.get(sessionId);
        if (session == null) throw new RuntimeException("Scoring session not found: " + sessionId);
        return session;
    }

    // ── Internal helpers ────────────────────────────────────────────────

    private ParticipantState getParticipant(ScoringSession session, Long id) {
        return session.participants.stream()
                .filter(p -> p.id.equals(id))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Participant not found: " + id));
    }

    private double aggregate(Collection<Double> scores, AggregationType type) {
        double sum = scores.stream().mapToDouble(Double::doubleValue).sum();
        return switch (type) {
            case SUM -> sum;
            case AVERAGE -> scores.isEmpty() ? 0 : sum / scores.size();
        };
    }

    private double computeDifference(Collection<Double> scores) {
        double max = scores.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double min = scores.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        return Math.abs(max - min);
    }

    /**
     * Determine new status after all jury scored a round.
     * Uses statusFlow: if all rounds done → final status, else middle status.
     */
    private String computeNewStatus(ScoringSession session, ParticipantState participant) {
        String finalStatus = session.statusFlow.get(session.statusFlow.size() - 1);
        if (participant.currentRound >= session.maxRoundsPerParticipant) {
            return finalStatus;
        }
        // Middle status (e.g. "FIRST_JUMP" for ski-jumping after round 1)
        int statusIndex = Math.min(participant.currentRound, session.statusFlow.size() - 2);
        return session.statusFlow.get(statusIndex + 1 < session.statusFlow.size() - 1
                ? statusIndex + 1 : statusIndex);
    }
}
