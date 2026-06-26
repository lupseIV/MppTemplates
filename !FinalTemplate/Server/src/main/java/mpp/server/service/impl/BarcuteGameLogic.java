package mpp.server.service.impl;

import mpp.model.Game;
import mpp.model.Player;
import mpp.model.Round;
import mpp.server.service.GameLogic;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class BarcuteGameLogic implements GameLogic {

    @Override
    public int calculateScore(String submission, String activeConfig) {
        if (!isValidMove(submission, activeConfig)) {
            return 0;
        }
        try {
            // Subject 2: Extract points values relative to chosen layout positions
            String[] elements = activeConfig.split(",");
            int targetIdx = Integer.parseInt(submission.trim());
            if (targetIdx >= 0 && targetIdx < elements.length) {
                return Integer.parseInt(elements[targetIdx].trim());
            }
        } catch (NumberFormatException e) {
            return 0;
        }
        return 0;
    }

    @Override
    public boolean isValidMove(String submission, String activeConfig) {
        if (submission == null || activeConfig == null) return false;
        try {
            int position = Integer.parseInt(submission.trim());
            String[] elements = activeConfig.split(",");
            return position >= 0 && position < elements.length;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public String determineNextPlayer(List<Round> currentRoundSubmissions, Game game) {
        // Turn-rotation algorithm based on order of entry
        List<Player> players = game.getPlayers();
        int tracksDone = currentRoundSubmissions.size();

        if (tracksDone < players.size()) {
            return players.get(tracksDone).getUsername();
        }
        return players.get(0).getUsername();
    }
}