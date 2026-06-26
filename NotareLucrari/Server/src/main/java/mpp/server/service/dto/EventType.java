package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    CREATED,
    UPDATED,
    DELETED,
    SCORE_SUBMITTED,
    PARTICIPANT_STATUS_CHANGED
}
