package mpp.server.service.dto;

import java.util.List;

public record GameDto(
        Long gameId,
        String status,
        List<String> players
) {}
