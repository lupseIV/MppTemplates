package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

public record GameStartEvent(
        List<String> players,
        Map<String, List<String>> playerLetters
) {}
