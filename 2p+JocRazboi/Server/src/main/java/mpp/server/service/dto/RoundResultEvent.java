package mpp.server.service.dto;

import java.util.Map;

public record RoundResultEvent(
        Map<String, String> roundChoices, // Cine ce a jucat în această rundă
        String roundWinner,               // Cine a câștigat runda (sau "DRAW")
        Map<String, Integer> currentScores, // Scorurile actualizate
        boolean isGameOver,               // S-au terminat cele 4 cărți?
        String finalWinner                // Câștigătorul final (doar dacă isGameOver=true)
) {
}
