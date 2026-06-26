package mpp.server.rest;

import mpp.server.service.JuryScoringService;
import mpp.server.service.JuryScoringService.ParticipantState;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Jury scoring & checkpoint REST controller.
 *
 * Supports TWO modes matching JuryScoringService:
 *
 * ── SCORING MODE (default) ──────────────────────────────────────
 *   Endpoints: GET participants, PUT status, POST score, GET review.
 *   Use for: ice-skating, ski-jumping, talent show, corector.
 *
 * ── CHECKPOINT MODE ─────────────────────────────────────────────
 *   Endpoints: GET participants, POST passage, GET checkpoint/{status}.
 *   Use for: cercetasi (scouts), relay races, checkpoint tracking.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - Auth checks: which jury/checkpoint person can do what.
 *   - /participants/review: only for corector, remove for others.
 *   - /passage and /checkpoint: only for checkpoint mode, remove for scoring.
 * ══════════════════════════════════════════════════════════════════
 */
@RestController
@RequestMapping("/api/scoring")
public class JuryScoringController {

    private final JuryScoringService scoringService;

    public JuryScoringController(JuryScoringService scoringService) {
        this.scoringService = scoringService;
    }

    // ── Get participants (optionally filtered by status) ────────────────

    /**
     * GET /api/scoring/{sessionId}/participants?status=PRESENTING
     *
     * Returns all participants, or only those with a specific status.
     * REST service for ski-jumping: "view participants by status".
     */
    @GetMapping("/{sessionId}/participants")
    public ResponseEntity<List<ParticipantState>> getParticipants(
            @PathVariable Long sessionId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(scoringService.getParticipants(sessionId, status));
    }

    // ── Change participant status ───────────────────────────────────────

    /**
     * PUT /api/scoring/{sessionId}/participants/{participantId}/status
     * Body: { "status": "PRESENTING" }
     *
     * Advance a participant's status (e.g. NO_PRESENTATION → PRESENTING).
     */
    @PutMapping("/{sessionId}/participants/{participantId}/status")
    public ResponseEntity<?> changeStatus(
            @PathVariable Long sessionId,
            @PathVariable Long participantId,
            @RequestBody Map<String, String> body) {
        try {
            String newStatus = body.get("status");
            ParticipantState result = scoringService.changeStatus(sessionId, participantId, newStatus);
            return ResponseEntity.ok(Map.of(
                    "participantId", result.id,
                    "name", result.name,
                    "status", result.status
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Submit score ────────────────────────────────────────────────────

    /**
     * POST /api/scoring/{sessionId}/participants/{participantId}/score
     * Body: { "juryAlias": "ion", "score": 8.5 }
     *
     * Jury member submits their score. When all jury members score,
     * status auto-updates and broadcast is sent.
     */
    @PostMapping("/{sessionId}/participants/{participantId}/score")
    public ResponseEntity<?> submitScore(
            @PathVariable Long sessionId,
            @PathVariable Long participantId,
            @RequestBody Map<String, Object> body) {
        try {
            String juryAlias = (String) body.get("juryAlias");
            double score = ((Number) body.get("score")).doubleValue();

            ParticipantState result = scoringService.submitScore(
                    sessionId, participantId, juryAlias, score);

            return ResponseEntity.ok(Map.of(
                    "participantId", result.id,
                    "name", result.name,
                    "status", result.status,
                    "totalScore", result.totalScore != null ? result.totalScore : "pending",
                    "currentRound", result.currentRound
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Get participants needing re-evaluation (corector pattern) ────────

    /**
     * GET /api/scoring/{sessionId}/participants/review
     *
     * Returns participants where the score difference exceeds the threshold.
     * For corector: papers needing RECORECTARE.
     */
    @GetMapping("/{sessionId}/participants/review")
    public ResponseEntity<List<ParticipantState>> getReviewNeeded(
            @PathVariable Long sessionId) {
        return ResponseEntity.ok(scoringService.getParticipantsNeedingReview(sessionId));
    }

    // ── Checkpoint mode endpoints ───────────────────────────────────────

    /**
     * POST /api/scoring/{sessionId}/participants/{participantId}/passage
     * Body: { "markedBy": "checkpoint2_person", "time": "14:32" }
     *
     * CHECKPOINT MODE ONLY. Marks that a participant passed through
     * this checkpoint. Advances their status to the next checkpoint.
     * For cercetasi: the checkpoint person marks a child's passage.
     */
    @PostMapping("/{sessionId}/participants/{participantId}/passage")
    public ResponseEntity<?> markPassage(
            @PathVariable Long sessionId,
            @PathVariable Long participantId,
            @RequestBody Map<String, String> body) {
        try {
            String markedBy = body.get("markedBy");
            String time = body.get("time");

            ParticipantState result = scoringService.markPassage(
                    sessionId, participantId, markedBy, time);

            return ResponseEntity.ok(Map.of(
                    "participantId", result.id,
                    "name", result.name,
                    "status", result.status,
                    "passageTimes", result.passageTimes
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/scoring/{sessionId}/checkpoint/{checkpointStatus}
     *
     * CHECKPOINT MODE ONLY. Get participants currently at a specific checkpoint.
     * For cercetasi: see which children are expected at your checkpoint.
     */
    @GetMapping("/{sessionId}/checkpoint/{checkpointStatus}")
    public ResponseEntity<List<ParticipantState>> getAtCheckpoint(
            @PathVariable Long sessionId,
            @PathVariable String checkpointStatus) {
        return ResponseEntity.ok(
                scoringService.getParticipantsAtCheckpoint(sessionId, checkpointStatus));
    }
}
