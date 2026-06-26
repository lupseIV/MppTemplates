package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

public record RoundResultEvent(
        Map<String, String> roundChoices,       // username -> cuvantul ghicit
        String targetWord,                       // cuvantul corect ales de server
        Map<String, Integer> roundScores,        // punctele obtinute in aceasta runda
        Map<String, Integer> totalScores,        // scorurile totale actualizate
        int roundNumber,                         // numarul rundei tocmai terminate
        boolean isGameOver,                      // s-au terminat toate rundele?
        String finalWinner,                      // castigatorul final (doar daca isGameOver)
        Map<String, List<String>> newLetters     // literele noi pt runda urmatoare (null daca gameOver)
) {
}
