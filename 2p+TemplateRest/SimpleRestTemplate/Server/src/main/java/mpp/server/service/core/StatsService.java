package mpp.server.service.core;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Game history queries — REST endpoint data.
 */
@Service
public class StatsService {

    private static final Logger log = LoggerFactory.getLogger(StatsService.class);

    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;
    private final RoundRepository roundRepo;

    public StatsService(GameRepository gameRepo,
                        ChoiceRepository choiceRepo,
                        RoundRepository roundRepo) {
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
        this.roundRepo = roundRepo;
    }

    // ── DTOs ────────────────────────────────────────────────────────────

    public record GameSummaryDto(
            Long gameId,
            String winner,
            int totalPoints,
            int duration,
            boolean won,
            List<ChoiceDto> choices
    ) {}

    public record ChoiceDto(
            String value,
            String extraValue,
            String result,
            int points
    ) {}

    public record RoundDto(
            int roundNumber,
            String roundData,
            int points,
            boolean completed,
            List<ChoiceDto> choices
    ) {}

    // ── Queries ─────────────────────────────────────────────────────────

    public List<GameSummaryDto> getPlayerGames(String alias) {
        List<Game> games = gameRepo.findFinishedByPlayerAlias(alias);
        return games.stream().map(g -> toSummary(g, alias)).toList();
    }

    public List<GameSummaryDto> getWonGames(String alias) {
        return gameRepo.findWonByPlayerAlias(alias).stream()
                .map(g -> toSummary(g, alias)).toList();
    }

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
        Long playerId = game.getPlayers().stream()
                .filter(p -> p.getUsername().equals(alias))
                .map(p -> p.getId())
                .findFirst().orElse(null);

        List<ChoiceDto> choices = playerId != null
                ? choiceRepo.findByGameIdAndPlayerId(game.getId(), playerId)
                    .stream().map(this::toChoiceDto).toList()
                : List.of();

        int totalPts = choices.stream().mapToInt(ChoiceDto::points).sum();
        int dur = game.getDuration() != null ? game.getDuration() : 0;

        return new GameSummaryDto(
                game.getId(), game.getWinner(), totalPts, dur,
                alias.equals(game.getWinner()), choices
        );
    }

    private ChoiceDto toChoiceDto(Choice c) {
        return new ChoiceDto(
                c.getValue(), c.getExtraValue(), c.getResult(),
                c.getPoints() != null ? c.getPoints() : 0
        );
    }
}
