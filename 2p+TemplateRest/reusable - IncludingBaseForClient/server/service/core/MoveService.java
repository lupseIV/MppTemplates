package mpp.server.service.core;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Player;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Move/Choice handling — validate turn, persist choices, advance turn.
 * All state from DB. No in-memory maps.
 *
 * Supports two modes:
 *   SEQUENTIAL (default): players take turns one at a time.
 *     validateTurn() checks game.currentTurn.
 *   SIMULTANEOUS: all players submit independently per round.
 *     validateTurn() only checks "hasn't already moved this round".
 *     Use haveAllPlayersMoved() to detect when to reveal results.
 *
 * Adapt per subject:
 *   - Use recordMove() with the right combination of fields
 *   - Grid games: row + col + result
 *   - Card/letter games: value + extraValue + result
 */
@Service
public class MoveService {

    private static final Logger log = LoggerFactory.getLogger(MoveService.class);

    private final ChoiceRepository choiceRepo;
    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;

    public MoveService(ChoiceRepository choiceRepo,
                       GameRepository gameRepo,
                       PlayerRepository playerRepo) {
        this.choiceRepo = choiceRepo;
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    // ── Turn validation ─────────────────────────────────────────────────

    /**
     * Validate that this player can make a move right now.
     *
     * SEQUENTIAL mode (simultaneousMode = false):
     *   Must be their turn (game.currentTurn == alias).
     *
     * SIMULTANEOUS mode (simultaneousMode = true):
     *   Only checks they haven't already moved this round.
     *   Anyone can submit in any order.
     *
     * @param simultaneousMode true for simultaneous games (Razboi, TOM)
     * @param roundId          current round ID (null for no-round games)
     */
    public void validateTurn(Game game, String alias, boolean simultaneousMode, Long roundId) {
        Player player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        if (simultaneousMode) {
            // Simultaneous: only check "hasn't moved this round"
            if (hasMovedThisRound(game.getId(), player.getId(), roundId)) {
                throw new RuntimeException("Already moved this round");
            }
        } else {
            // Sequential: strict turn order
            if (!game.isPlayerTurn(alias)) {
                throw new RuntimeException("Not your turn. Current turn: " + game.getCurrentTurn());
            }
        }
    }

    /**
     * Sequential-mode shorthand (default behavior).
     */
    public void validateTurn(Game game, String alias) {
        validateTurn(game, alias, false, null);
    }

    /**
     * Check if a player has already moved in the current round.
     * Uses DB query — no in-memory tracking.
     */
    public boolean hasMovedThisRound(Long gameId, Long playerId, Long roundId) {
        if (roundId == null) {
            return !choiceRepo.findByGameIdAndPlayerId(gameId, playerId).isEmpty();
        }
        return !choiceRepo.findByGameIdAndPlayerIdAndRoundId(gameId, playerId, roundId).isEmpty();
    }

    /**
     * Check if ALL players in a game have moved this round.
     * For simultaneous mode: call this after each move to know when to reveal.
     */
    public boolean haveAllPlayersMoved(Game game, Long roundId) {
        for (Player p : game.getPlayers()) {
            if (!hasMovedThisRound(game.getId(), p.getId(), roundId)) {
                return false;
            }
        }
        return true;
    }

    // ── Attempt tracking ────────────────────────────────────────────────

    /**
     * Count how many moves a player has made in a game.
     * For attempt-based games (Indiciu max 4, Memory max 10).
     */
    public int getAttemptCount(Long gameId, Long playerId) {
        return choiceRepo.findByGameIdAndPlayerId(gameId, playerId).size();
    }

    /**
     * Check if player has reached the maximum attempts.
     * Returns true if maxAttempts is set and reached.
     */
    public boolean hasReachedMaxAttempts(Game game, Long playerId) {
        if (game.getMaxAttempts() == null) return false;
        return getAttemptCount(game.getId(), playerId) >= game.getMaxAttempts();
    }

    // ── Record a move ───────────────────────────────────────────────────

    /**
     * Persist a player's choice/move to the database.
     * This is the generic version — pass null for fields you don't need.
     *
     * @return the saved Choice entity
     */
    @Transactional
    public Choice recordMove(Game game, Player player, Round round,
                             Integer row, Integer col,
                             String value, String extraValue,
                             String result, int points) {
        Choice choice = Choice.builder()
                .game(game)
                .player(player)
                .round(round)
                .row(row)
                .col(col)
                .value(value)
                .extraValue(extraValue)
                .result(result)
                .points(points)
                .build();
        choice = choiceRepo.save(choice);
        log.info("Move recorded: gameId={}, player={}, result={}, points={}",
                game.getId(), player.getUsername(), result, points);
        return choice;
    }

    /**
     * Shorthand for grid-based moves (row, col, result, points).
     */
    @Transactional
    public Choice recordGridMove(Game game, Player player, Round round,
                                 int row, int col, String result, int points) {
        return recordMove(game, player, round, row, col, null, null, result, points);
    }

    /**
     * Shorthand for value-based moves (card/letter picks).
     */
    @Transactional
    public Choice recordValueMove(Game game, Player player, Round round,
                                  String value, String extraValue, String result, int points) {
        return recordMove(game, player, round, null, null, value, extraValue, result, points);
    }

    // ── Turn advancement ────────────────────────────────────────────────

    /**
     * Advance to the next player's turn based on the players list order.
     * For single-player games, currentTurn stays the same.
     */
    @Transactional
    public void advanceTurn(Game game) {
        List<Player> players = game.getPlayers();
        if (players.size() <= 1) return; // single-player: no turn change

        String current = game.getCurrentTurn();
        int currentIdx = -1;
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getUsername().equals(current)) {
                currentIdx = i;
                break;
            }
        }
        int nextIdx = (currentIdx + 1) % players.size();
        game.setCurrentTurn(players.get(nextIdx).getUsername());
        gameRepo.update(game);
        log.debug("Turn advanced: gameId={}, newTurn={}", game.getId(), game.getCurrentTurn());
    }

    // ── Queries ─────────────────────────────────────────────────────────

    /**
     * Get all choices for a game.
     */
    public List<Choice> getGameMoves(Long gameId) {
        return choiceRepo.findByGameId(gameId);
    }

    /**
     * Get all choices for a game + player.
     */
    public List<Choice> getPlayerMoves(Long gameId, Long playerId) {
        return choiceRepo.findByGameIdAndPlayerId(gameId, playerId);
    }

    /**
     * Get all choices for a game + round.
     */
    public List<Choice> getRoundMoves(Long gameId, Long roundId) {
        return choiceRepo.findByGameIdAndRoundId(gameId, roundId);
    }

    /**
     * Compute total points for a player in a game.
     */
    public int getPlayerTotalPoints(Long gameId, Long playerId) {
        return choiceRepo.findByGameIdAndPlayerId(gameId, playerId).stream()
                .mapToInt(c -> c.getPoints() != null ? c.getPoints() : 0)
                .sum();
    }
}
