package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    // --- Generic CRUD ---
    CREATED,
    UPDATED,
    DELETED,

    // --- Lobby / join ---
    PLAYER_JOINED,
    GAME_READY,           // enough players joined, game can start

    // --- Configuration ---
    CONFIG_SELECTED,      // a player chose the game configuration

    // --- Turn-based gameplay ---
    GAME_STARTED,
    TURN_CHANGED,         // next player's turn
    MOVE_MADE,            // a player made a move/choice
    ROUND_ENDED,
    GAME_OVER,

    // --- Jury / scoring ---
    SCORE_SUBMITTED,
    PARTICIPANT_STATUS_CHANGED
}
