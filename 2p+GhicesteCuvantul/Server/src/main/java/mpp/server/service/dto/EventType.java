package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    GAME_START,
    GAME_WORDS_REGISTERED,
    GAME_CORRECT_GUESS,
    NEW_ROUND_EVENT,
    NEXT_TURN_EVENT,
    GAME_OVER
}
