package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    JOINED,
    GAME_START,
    ROUND_RESULT,
    GAME_FINISHED
}
