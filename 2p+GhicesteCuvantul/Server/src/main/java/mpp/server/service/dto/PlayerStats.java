package mpp.server.service.dto;

import java.util.List;

public record PlayerStats(
        List<String> letters,
        Integer score
) {
}
