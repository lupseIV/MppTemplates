package mpp.server.service;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Player stats and game history query service.
 *
 * Covers REST 1 pattern: "for a specific player, show filtered game history".
 *
 * Adapt per subject:
 *   - Change filter criteria (min points, min rounds, date range)
 *   - Change what data is returned per game
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class PlayerStatsService {

    private static final Logger log = LoggerFactory.getLogger(PlayerStatsService.class);

    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;
    private final RoundRepository roundRepo;
    private final PlayerRepository playerRepo;

    public PlayerStatsService(GameRepository gameRepo,
                              ChoiceRepository choiceRepo,
                              RoundRepository roundRepo,
                              PlayerRepository playerRepo) {
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
        this.roundRepo = roundRepo;
        this.playerRepo = playerRepo;
    }

    // ── DTOs ────────────────────────────────────────────────────────────

    public record GameSummary(
            Long gameId,
            int totalRounds,
            int totalPoints,
            boolean won,
            List<RoundDetail> rounds
    ) {}

    public record RoundDetail(
            int roundNumber,
            int pointsEarned,
            List<ChoiceDetail> choices
    ) {}

    public record ChoiceDetail(
            String value,
            String extraValue,
            String result,
            int points
    ) {}

    public record CareerStats(
            String alias,
            int totalGamesPlayed,
            int totalGamesWon,
            int totalPoints,
            double avgPointsPerGame,
            double winRate
    ) {}

    // ── REST 1: Filtered game history ───────────────────────────────────

    /**
     * Get all finished games for a player with full round/choice breakdown.
     */
    public List<GameSummary> getPlayerGames(String alias) {
        log.debug("Fetching game history for alias={}", alias);
        var player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        List<Game> games = gameRepo.findFinishedByPlayerAlias(alias);
        log.info("Found {} finished games for alias={}", games.size(), alias);

        return games.stream()
                .map(g -> toGameSummary(g, player.getId(), alias))
                .toList();
    }

    /**
     * Get won games with at least minPoints.
     */
    public List<GameSummary> getWonGamesWithMinPoints(String alias, int minPoints) {
        log.debug("Fetching won games for alias={}, minPoints={}", alias, minPoints);
        var player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        return gameRepo.findWonByPlayerAlias(alias).stream()
                .map(g -> toGameSummary(g, player.getId(), alias))
                .filter(gs -> gs.totalPoints() >= minPoints)
                .toList();
    }

    // ── Career stats ────────────────────────────────────────────────────

    public CareerStats getCareerStats(String alias) {
        log.debug("Computing career stats for alias={}", alias);

        List<Game> allGames = gameRepo.findFinishedByPlayerAlias(alias);
        long won = allGames.stream().filter(g -> alias.equals(g.getWinner())).count();

        var player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        int totalPoints = allGames.stream()
                .flatMap(g -> choiceRepo.findByGameIdAndPlayerId(g.getId(), player.getId()).stream())
                .mapToInt(Choice::getPoints)
                .sum();

        int played = allGames.size();
        double avg = played > 0 ? (double) totalPoints / played : 0;
        double winRate = played > 0 ? (double) won / played : 0;

        return new CareerStats(alias, played, (int) won, totalPoints, avg, winRate);
    }

    // ── Helper ──────────────────────────────────────────────────────────

    private GameSummary toGameSummary(Game game, Long playerId, String alias) {
        List<Round> rounds = roundRepo.findByGameId(game.getId());
        int totalPts = 0;
        List<RoundDetail> details = new ArrayList<>();

        for (Round r : rounds) {
            List<Choice> roundChoices = choiceRepo.findByGameIdAndPlayerIdAndRoundId(
                    game.getId(), playerId, r.getId());

            int roundPts = roundChoices.stream().mapToInt(Choice::getPoints).sum();
            totalPts += roundPts;

            List<ChoiceDetail> choiceDetails = roundChoices.stream()
                    .map(c -> new ChoiceDetail(c.getValue(), c.getExtraValue(),
                            c.getResult(), c.getPoints()))
                    .toList();

            details.add(new RoundDetail(r.getRoundNumber(), roundPts, choiceDetails));
        }

        return new GameSummary(game.getId(), rounds.size(), totalPts,
                alias.equals(game.getWinner()), details);
    }
}
