package mpp.server.service.dto;

import java.util.List;

/**
 * Broadcast when the designated player selects a game configuration.
 * All clients receive the chosen config to display.
 */
public record ConfigSelectedEvent(
        Long gameId,
        String selectedBy,
        List<String> configValues   // the chosen configuration values
) {}
