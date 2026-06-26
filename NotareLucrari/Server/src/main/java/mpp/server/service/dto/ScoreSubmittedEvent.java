package mpp.server.service.dto;

/**
 * Broadcast when a jury member submits a score (jury-type subjects).
 */
public record ScoreSubmittedEvent(
        Long participantId,
        String grader,
        String status
) {}
