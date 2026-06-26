package mpp.server.service.dto;

import java.util.List;
import java.util.Set;

/**
 * REST endpoint 3: players in a game + their 3 initial object positions.
 */
public record GamePlayersDto(
        Long gameId,
        String status,
        List<PlayerPositionsDto> players
) {
    public record PlayerPositionsDto(
            String username,
            Set<Integer> positions
    ) {}
}
