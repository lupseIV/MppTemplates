package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    CREATED,
    UPDATED,
    DELETED,
    GAME_START,
    ROUND_COMPLETE,
}
