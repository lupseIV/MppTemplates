package mpp.server.service.dto;

/**
 * Broadcast when a jury member submits a score (jury-type subjects).
 */
public record ScoreSubmittedEvent(
        Long gameId,
        Long participantId,
        String participantName,
        String juryAlias,
        double score,
        Double totalScore,      // null if not all jury members have scored yet
        String newStatus        // "PENDING", "FINISHED", etc.
) {}
