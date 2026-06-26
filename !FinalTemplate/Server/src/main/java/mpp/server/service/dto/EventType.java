package mpp.server.service.dto;

/**
 * Extensible event types for WebSocket broadcasts.
 * Add new values as needed per exam subject.
 */
public enum EventType {
    ALL_PLAYERS_JOINED,
    ALL_CONFIGS_PICKED,
    GENERATED,
     ROUND_END, //daca e nevoie sa evalueze serverul de la toti odata si apoi sa trimita eventual un clasament
    GAME_FINISH
}
