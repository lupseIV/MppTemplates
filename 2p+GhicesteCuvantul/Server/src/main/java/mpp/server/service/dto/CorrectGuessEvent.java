package mpp.server.service.dto;

import java.util.Map;

public record CorrectGuessEvent(
        String guessed,
        String word,
        String guesser,
        Map<String, Integer> scores
) {
}
