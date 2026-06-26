package mpp.server.service.dto;

/**
 * Event types for WebSocket broadcasts.
 */
public enum EventType {
    // CRUD (generic)
    CREATED,
    UPDATED,
    DELETED,

    // Game lifecycle
    PLAYER_JOINED,
    GAME_STARTED,
    MOVE_MADE,
    ROUND_REVEAL,
    GAME_OVER,

    // Player-private (sent to /topic/updates/{alias})
    HAND_DEALT
}
