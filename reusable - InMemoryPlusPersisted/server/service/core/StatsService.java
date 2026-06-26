package mpp.server.service.core;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Position;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.PositionRepository;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Game history queries — REST 1 patterns.
 * Returns records (DTOs) built from DB entities.
 *
 * Adapt per subject:
 *   - Add filtering logic for subject-specific REST 1 requirements
 *   - E.g. "games where player hit at least 1 boat" → filter on Choice.result == "HIT"
 */
@Service
public class StatsService {

    private static final Logger log = LoggerFactory.getLogger(StatsService.class);

    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;
    private final RoundRepository roundRepo;
    private final PositionRepository positionRepo;

    public StatsService(GameRepository gameRepo,
                        ChoiceRepository choiceRepo,
                        RoundRepository roundRepo,
                        PositionRepository positionRepo) {
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
        this.roundRepo = roundRepo;
        this.positionRepo = positionRepo;
    }

    // ── DTOs ────────────────────────────────────────────────────────────

    public record GameSummaryDto(
            Long gameId,
            String winner,
            int totalPoints,
            int duration,
            boolean won,
            List<ChoiceDto> choices,
            List<PositionDto> config
    ) {}

    public record ChoiceDto(
            int row,
            int col,
            String value,
            String extraValue,
            String result,
            int points
    ) {}

    public record PositionDto(
            int row,
            int col,
            String owner,
            String label
    ) {}

    public record RoundDto(
            int roundNumber,
            String roundData,
            int points,
            boolean completed,
            List<ChoiceDto> choices
    ) {}

    public record LeaderboardEntryDto(
            String alias,
            int totalPoints,
            int duration,
            int attempts
    ) {}

    // ── Queries ─────────────────────────────────────────────────────────

    /**
     * Get all finished games for a player with choices and config.
     */
    public List<GameSummaryDto> getPlayerGames(String alias) {
        log.debug("Fetching games for alias={}", alias);
        List<Game> games = gameRepo.findFinishedByPlayerAlias(alias);

        return games.stream()
                .map(g -> toSummary(g, alias))
                .toList();
    }

    /**
     * Get won games for a player.
     */
    public List<GameSummaryDto> getWonGames(String alias) {
        return gameRepo.findWonByPlayerAlias(alias).stream()
                .map(g -> toSummary(g, alias))
                .toList();
    }

    /**
     * Get all finished games (for leaderboard building).
     */
    public List<Game> getAllFinishedGames() {
        return gameRepo.findByStatus(mpp.model.GameStatus.FINISHED);
    }

    /**
     * Get rounds with choices for a specific game.
     */
    public List<RoundDto> getGameRounds(Long gameId, Long playerId) {
        List<Round> rounds = roundRepo.findByGameId(gameId);
        return rounds.stream()
                .map(r -> {
                    List<ChoiceDto> choices = choiceRepo
                            .findByGameIdAndPlayerIdAndRoundId(gameId, playerId, r.getId())
                            .stream().map(this::toChoiceDto).toList();
                    int pts = choices.stream().mapToInt(ChoiceDto::points).sum();
                    return new RoundDto(r.getRoundNumber(), r.getRoundData(), pts,
                            Boolean.TRUE.equals(r.getCompleted()), choices);
                })
                .toList();
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    private GameSummaryDto toSummary(Game game, String alias) {
        // Find player ID for this alias
        Long playerId = game.getPlayers().stream()
                .filter(p -> p.getUsername().equals(alias))
                .map(p -> p.getId())
                .findFirst().orElse(null);

        List<ChoiceDto> choices = playerId != null
                ? choiceRepo.findByGameIdAndPlayerId(game.getId(), playerId)
                    .stream().map(this::toChoiceDto).toList()
                : List.of();

        List<PositionDto> config = positionRepo.findByGameId(game.getId())
                .stream().map(this::toPositionDto).toList();

        int totalPts = choices.stream().mapToInt(ChoiceDto::points).sum();
        int dur = game.getDuration() != null ? game.getDuration() : 0;

        return new GameSummaryDto(
                game.getId(), game.getWinner(), totalPts, dur,
                alias.equals(game.getWinner()), choices, config
        );
    }

    private ChoiceDto toChoiceDto(Choice c) {
        return new ChoiceDto(
                c.getRow() != null ? c.getRow() : -1,
                c.getCol() != null ? c.getCol() : -1,
                c.getValue(), c.getExtraValue(), c.getResult(),
                c.getPoints() != null ? c.getPoints() : 0
        );
    }

    private PositionDto toPositionDto(Position p) {
        return new PositionDto(p.getRow(), p.getCol(), p.getOwner(), p.getLabel());
    }
}
