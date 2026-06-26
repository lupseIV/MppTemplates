package mpp.server.service.dto;

import java.util.List;

public record RoundEndDto(
        int roundNumber,
        String roundContext,        // E.g., The chosen letter 'A' or chosen Config matrix string
        List<PlayerScoreSnapshot> playerScores // Quick list of scores for this turn
) {}

