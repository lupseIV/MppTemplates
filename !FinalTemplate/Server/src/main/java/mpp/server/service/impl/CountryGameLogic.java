package mpp.server.service.impl;

import mpp.model.Game;
import mpp.model.Player;
import mpp.model.Round;
import mpp.server.service.GameLogic;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@Primary
public class CountryGameLogic implements GameLogic {

    @Override
    public int calculateScore(String submission, String activeConfig) {
        if (!isValidMove(submission, activeConfig)) {
            return 0; // Rule 3: 0 puncte daca nu incepe cu litera ceruta sau e incorect
        }
        // Basic point implementation placeholder or static point score parsing
        return 10;
    }

    @Override
    public boolean isValidMove(String submission, String activeConfig) {
        if (submission == null || submission.trim().isEmpty() || activeConfig == null) {
            return false;
        }
        // Extract required prefix letter (Assuming config structure contains target context details)
        String targetPrefix = activeConfig.trim().substring(0, 1).toLowerCase();
        return submission.trim().toLowerCase().startsWith(targetPrefix);
    }

    @Override
    public String determineNextPlayer(List<Round> currentRoundSubmissions, Game game) {
        // Rule 2: Order sorted ascendingly by age
        List<Player> sortedPlayers = game.getPlayers().stream()
                .sorted(Comparator.comparingInt(Player::getAge))
                .toList();

        int submissionsCount = currentRoundSubmissions.size();
        if (submissionsCount < sortedPlayers.size()) {
            return sortedPlayers.get(submissionsCount).getUsername();
        }
        return sortedPlayers.get(0).getUsername();
    }
}