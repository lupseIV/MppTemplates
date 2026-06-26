package mpp.server.service;

import jakarta.transaction.Transactional;
import mpp.model.GradingStatus;
import mpp.model.Organizer;
import mpp.model.Paper;
import mpp.model.Participant;
import mpp.repository.OrganizerRepository;
import mpp.repository.ParticipantRepository;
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
    private final ParticipantRepository participantRepo;
    private final OrganizerRepository organizerRepo;

    public JuryScoringService(EventService eventService, ParticipantRepository participantRepo, OrganizerRepository organizerRepo) {
        this.eventService = eventService;
        this.participantRepo = participantRepo;
        this.organizerRepo = organizerRepo;
    }

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    /**
     * Advance a participant's status to the next in the flow.
     * E.g. NO_PRESENTATION → PRESENTING.
     * Only allowed if participant is in a "changeable" status (not final).
     */
//    public ParticipantState changeStatus(Long sessionId, Long participantId, String newStatus) {
//        ScoringSession session = getSession(sessionId);
//        ParticipantState participant = getParticipant(session, participantId);
//
//        String finalStatus = session.statusFlow.get(session.statusFlow.size() - 1);
//        if (participant.status.equals(finalStatus)) {
//            throw new RuntimeException("Participant already in final status: " + finalStatus);
//        }
//
//        if (!session.statusFlow.contains(newStatus)) {
//            throw new RuntimeException("Invalid status: " + newStatus
//                    + ". Valid: " + session.statusFlow);
//        }
//
//        participant.status = newStatus;
//
//        eventService.broadcast(new Event<>(EventType.PARTICIPANT_STATUS_CHANGED,
//                Map.of("participantId", participantId,
//                        "name", participant.name,
//                        "newStatus", newStatus)));
//
//        log.info("Status changed: participant={}, newStatus={}", participant.name, newStatus);
//        return participant;
//    }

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
    @Transactional
    public ParticipantDto submitScore(Long participantId, String juryAlias, double score) {
        // 1. Fetch data safely
        Participant participant = participantRepo.findById(participantId).orElseThrow(() ->
                new IllegalStateException("Participant not found: " + participantId)
        );

        Organizer jury = organizerRepo.findByUsername(juryAlias).orElseThrow(() ->
                new IllegalStateException("Jury member not found: " + juryAlias)
        );

        Paper paper = participant.getPaper();
        if (paper == null) {
            throw new IllegalStateException("Participant does not have an assigned paper.");
        }

        Map<Organizer, Integer> roundScores = paper.getGrades();

        // 2. Validate maximum scores *before* adding the new one
        if (roundScores.size() >= 2 && !roundScores.containsKey(jury)) {
            throw new RuntimeException("Participant " + participant.getFirstName() + " " + participant.getLastName()
                    + " already has maximum number of scores (2).");
        }

        if (roundScores.containsKey(jury)) {
            throw new RuntimeException("Jury member " + juryAlias
                    + " already scored participant " + participant.getFirstName() + " " + participant.getLastName());
        }

        roundScores.put(jury, (int) score);

        if (roundScores.size() == 2) {
            double diff = computeDifference(roundScores.values());
            if (diff <= 1.0) {
                paper.setGradingStatus(GradingStatus.OK); // Or GradingStatus.OK depending on your enum naming
            } else {
                paper.setGradingStatus(GradingStatus.RECORECTARE);
            }
        }

        // Save changes to the database
        participantRepo.save(participant);

        // 5. Broadcast real-time event via WebSockets
        eventService.broadcast(new Event<>(EventType.SCORE_SUBMITTED,
                new ScoreSubmittedEvent(
                        participantId,
                        juryAlias,
                        paper.getGradingStatus().toString() // Extracted from paper safely
                )));

        // 6. Map and return the output DTO correctly
        String firstJury = roundScores.keySet().stream().map(Organizer::getUsername).findFirst().orElse(null);
        String secondJury = roundScores.keySet().stream().map(Organizer::getUsername).filter(p -> p.equals(firstJury)).findFirst().orElse(null);

        return new ParticipantDto(
                participant.getId(),
                paper.getGradingStatus().toString(),
                firstJury,
                secondJury
        );
    }

    // Clean inline helper to calculate min/max differences safely
    private double computeDifference(Collection<Integer> scores) {
        if (scores == null || scores.isEmpty()) return 0;
        int max = scores.stream().mapToInt(Integer::intValue).max().orElse(0);
        int min = scores.stream().mapToInt(Integer::intValue).min().orElse(0);
        return Math.abs(max - min);
    }

    // ── Query ───────────────────────────────────────────────────────────

    /**
     * Get all participants, optionally filtered by status.
     */
    @Transactional
    public List<ParticipantDto> getParticipants() {
        return participantRepo.findAll().stream()
                .map(p -> {
                    // 1. Safe Null check for the associated paper relation
                    if (p.getPaper() == null) {
                        return new ParticipantDto(p.getId(), "PENDING", null, null);
                    }

                    var paper = p.getPaper();
                    var gradesMap = paper.getGrades();

                    // 2. Extract the first jury member username safely (if any exists)
                    String firstJury = gradesMap.keySet().stream()
                            .map(Organizer::getUsername) // Extract username String from entity
                            .findFirst()
                            .orElse("Not Graded Yet");
                    String secondJury = gradesMap.keySet().stream()
                            .map(Organizer::getUsername) // Extract username String from entity
                            .filter(s -> s.equals(firstJury))
                            .findFirst()
                            .orElse("Not Graded Yet");

                    return new ParticipantDto(
                            p.getId(),
                            paper.getGradingStatus().toString(),
                            firstJury,
                            secondJury
                    );
                })
                .collect(Collectors.toList());
    }
    // ── Internal helpers ────────────────────────────────────────────────

//    private ParticipantState getParticipant(ScoringSession session, Long id) {
//        return session.participants.stream()
//                .filter(p -> p.id.equals(id))
//                .findFirst()
//                .orElseThrow(() -> new RuntimeException("Participant not found: " + id));
//    }
//
//    private double aggregate(Collection<Double> scores, AggregationType type) {
//        double sum = scores.stream().mapToDouble(Double::doubleValue).sum();
//        return switch (type) {
//            case SUM -> sum;
//            case AVERAGE -> scores.isEmpty() ? 0 : sum / scores.size();
//        };
//    }
//
//
//    /**
//     * Determine new status after all jury scored a round.
//     * Uses statusFlow: if all rounds done → final status, else middle status.
//     */
//    private String computeNewStatus(ScoringSession session, ParticipantState participant) {
//        String finalStatus = session.statusFlow.get(session.statusFlow.size() - 1);
//        if (participant.currentRound >= session.maxRoundsPerParticipant) {
//            return finalStatus;
//        }
//        // Middle status (e.g. "FIRST_JUMP" for ski-jumping after round 1)
//        int statusIndex = Math.min(participant.currentRound, session.statusFlow.size() - 2);
//        return session.statusFlow.get(statusIndex + 1 < session.statusFlow.size() - 1
//                ? statusIndex + 1 : statusIndex);
//    }
}
