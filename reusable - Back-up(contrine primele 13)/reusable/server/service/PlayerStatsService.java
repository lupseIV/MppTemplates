package mpp.server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Player stats and game history query service.
 *
 * Covers REST 1 pattern: "for a specific player, show filtered game history".
 * E.g. "all games where player won with >= 5 points, with per-round breakdown".
 *
 * Adapt per subject:
 *   - Change filter criteria (min points, min rounds, date range)
 *   - Change what data is returned per game (rounds, positions, percentages)
 *   - Add career aggregates (total wins, avg score, etc.)
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class PlayerStatsService {

    private static final Logger log = LoggerFactory.getLogger(PlayerStatsService.class);

    // TODO: inject repos
    // private final GameRepository gameRepo;
    // private final ChoiceRepository choiceRepo;
    // private final RoundRepository roundRepo;

    // ── DTOs for query results ──────────────────────────────────────────

    /**
     * Summary of a single game for a player.
     * Adapt fields per subject.
     */
    public record GameSummary(
            Long gameId,
            int totalRounds,
            int totalPoints,
            boolean won,
            List<RoundDetail> rounds
    ) {}

    /**
     * Per-round breakdown within a game.
     * Adapt fields per subject.
     */
    public record RoundDetail(
            int roundNumber,
            Integer position,        // player's position at end of round (board games)
            int pointsEarned,
            double pointPercentage   // % of total game points earned this round
    ) {}

    /**
     * Career stats for a player.
     */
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
     * Get all games where a player won with at least minPoints.
     *
     * Adapt the filter per subject:
     *   - Min points threshold
     *   - Win condition (most points, first to finish, etc.)
     *   - Additional filters (date range, opponent, etc.)
     *
     * @param alias     player alias
     * @param minPoints minimum points to include (e.g. 5)
     * @return filtered list of game summaries
     */
    public List<GameSummary> getWonGamesWithMinPoints(String alias, int minPoints) {
        // TODO: implement with actual DB queries
        // Example query logic:
        //
        // List<Game> games = gameRepo.findFinishedGamesByPlayer(alias);
        // return games.stream()
        //     .filter(g -> g.getWinner().equals(alias))
        //     .filter(g -> getPlayerPoints(g, alias) >= minPoints)
        //     .map(g -> toGameSummary(g, alias))
        //     .toList();

        log.warn("getWonGamesWithMinPoints not yet implemented — returning empty list");
        return List.of();
    }

    // ── Career stats ────────────────────────────────────────────────────

    /**
     * Get overall career stats for a player.
     */
    public CareerStats getCareerStats(String alias) {
        // TODO: implement with actual DB queries
        //
        // int played = gameRepo.countFinishedGamesByPlayer(alias);
        // int won = gameRepo.countWonGamesByPlayer(alias);
        // int totalPts = choiceRepo.sumPointsByPlayer(alias);
        // double avg = played > 0 ? (double) totalPts / played : 0;
        // double winRate = played > 0 ? (double) won / played : 0;
        // return new CareerStats(alias, played, won, totalPts, avg, winRate);

        log.warn("getCareerStats not yet implemented");
        return new CareerStats(alias, 0, 0, 0, 0.0, 0.0);
    }

    // ── Helper: build GameSummary from DB entities ──────────────────────

    /**
     * Convert a Game entity + its rounds/choices into a GameSummary DTO.
     * Adapt per subject.
     */
    // private GameSummary toGameSummary(Game game, String alias) {
    //     List<Round> rounds = game.getRounds();
    //     int totalPts = 0;
    //     List<RoundDetail> details = new ArrayList<>();
    //
    //     for (Round r : rounds) {
    //         int roundPts = r.getChoices().stream()
    //             .filter(c -> alias.equals(c.getPlayer().getUsername()))
    //             .mapToInt(Choice::getPoints)
    //             .sum();
    //         totalPts += roundPts;
    //         details.add(new RoundDetail(r.getRoundNumber(), null, roundPts, 0));
    //     }
    //
    //     // Calculate percentages
    //     final int total = totalPts;
    //     details = details.stream()
    //         .map(d -> new RoundDetail(d.roundNumber(), d.position(), d.pointsEarned(),
    //             total > 0 ? (double) d.pointsEarned() / total * 100 : 0))
    //         .toList();
    //
    //     return new GameSummary(game.getId(), rounds.size(), totalPts,
    //         alias.equals(game.getWinner()), details);
    // }
}
