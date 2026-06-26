package mpp.server.service;

import mpp.model.Game;
import mpp.model.Round;

import java.util.List;

//TODO create implementations
public interface GameLogic {
    // Computes the score for submissions using the chosen game configuration rules
    int calculateScore(String submission, String activeConfig);

    // Validates if a submission complies with game constraints (e.g. valid category word or in-bounds grid movement)
    boolean isValidMove(String submission, String activeConfig);

    // Determines who takes the next turn (e.g. sorted by age or entry order)
    String determineNextPlayer(List<Round> currentRoundSubmissions, Game game);
}