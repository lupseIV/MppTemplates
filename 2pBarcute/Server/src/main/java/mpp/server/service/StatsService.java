package mpp.server.service;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Position;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.PositionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Requirement 4: REST service for viewing all games played by a user.
 * For each game: participant IDs, boat positions, number of attempts per player, winner.
 */
@Service
public class StatsService {

    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;
    private final PositionRepository positionRepo;

    public StatsService(GameRepository gameRepo, ChoiceRepository choiceRepo, PositionRepository positionRepo) {
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
        this.positionRepo = positionRepo;
    }

    @Transactional(readOnly = true)
    public List<GameSummaryDto> getPlayerHistory(String alias) {
        List<Game> games = gameRepo.findFinishedByPlayerAlias(alias);
        return games.stream().map(g -> toSummary(g, alias)).collect(Collectors.toList());
    }

    private GameSummaryDto toSummary(Game game, String requestingAlias) {
        List<Choice> allChoices = choiceRepo.findByGameId(game.getId());
        List<Position> allPositions = positionRepo.findByGameId(game.getId());

        String p1 = game.getPlayer1() != null ? game.getPlayer1().getUsername() : "?";
        String p2 = game.getPlayer2() != null ? game.getPlayer2().getUsername() : "?";

        long attemptsP1 = allChoices.stream()
                .filter(c -> c.getPlayer() != null && p1.equals(c.getPlayer().getUsername()))
                .count();
        long attemptsP2 = allChoices.stream()
                .filter(c -> c.getPlayer() != null && p2.equals(c.getPlayer().getUsername()))
                .count();

        List<PositionDto> positionDtos = allPositions.stream()
                .map(p -> new PositionDto(p.getRow(), p.getCol(), p.getOwner(), p.getLabel()))
                .collect(Collectors.toList());

        return new GameSummaryDto(
                game.getId(),
                p1,
                p2,
                positionDtos,
                (int) attemptsP1,
                (int) attemptsP2,
                game.getWinner(),
                game.getDuration()
        );
    }

    // ── DTOs ──

    public record GameSummaryDto(
            Long gameId,
            String player1,
            String player2,
            List<PositionDto> positions,
            int attemptsPlayer1,
            int attemptsPlayer2,
            String winner,
            Integer duration
    ) {}

    public record PositionDto(
            int row,
            int col,
            String owner,
            String label
    ) {}
}
