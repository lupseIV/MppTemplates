package mpp.server.service.dto;

import java.util.List;

/**
 * Broadcast when a player joins the lobby.
 * Contains the updated player list so all clients can refresh.
 */
public record PlayerJoinedEvent(
        String alias,
        int currentCount,
        int requiredCount,
        List<String> allPlayers,
        boolean gameReady    // true when currentCount == requiredCount
) {}
