package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

/**
 * Sent when 3 players have joined and the game starts.
 * boards: username -> "_ _ _ _ _ _ _ _ _" (all blank initially)
 */
public record GameStartDto(
        Long gameId,
        List<String> players,
        Map<String, String> boards,
        int currentRound
) {}
