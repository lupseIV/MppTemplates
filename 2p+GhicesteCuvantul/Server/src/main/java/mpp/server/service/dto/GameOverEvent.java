package mpp.server.service.dto;

import java.util.Map;

public record GameOverEvent(
        String winner,
        Map<String, Integer> scores
) {
}
