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
 *
 * Supports SEQUENTIAL (strict turns) and SIMULTANEOUS (all submit per round) modes.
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

    public void validateTurn(Game game, String alias, boolean simultaneousMode, Long roundId) {
        Player player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        if (simultaneousMode) {
            if (hasMovedThisRound(game.getId(), player.getId(), roundId)) {
                throw new RuntimeException("Already moved this round");
            }
        } else {
            if (!game.isPlayerTurn(alias)) {
                throw new RuntimeException("Not your turn. Current turn: " + game.getCurrentTurn());
            }
        }
    }

    public void validateTurn(Game game, String alias) {
        validateTurn(game, alias, false, null);
    }

    public boolean hasMovedThisRound(Long gameId, Long playerId, Long roundId) {
        if (roundId == null) {
            return !choiceRepo.findByGameIdAndPlayerId(gameId, playerId).isEmpty();
        }
        return !choiceRepo.findByGameIdAndPlayerIdAndRoundId(gameId, playerId, roundId).isEmpty();
    }

    public boolean haveAllPlayersMoved(Game game, Long roundId) {
        for (Player p : game.getPlayers()) {
            if (!hasMovedThisRound(game.getId(), p.getId(), roundId)) {
                return false;
            }
        }
        return true;
    }

    // ── Record a move ───────────────────────────────────────────────────

    @Transactional
    public Choice recordMove(Game game, Player player, Round round,
                             String value, String extraValue,
                             String result, int points) {
        Choice choice = Choice.builder()
                .game(game)
                .player(player)
                .round(round)
                .value(value)
                .extraValue(extraValue)
                .result(result)
                .points(points)
                .build();
        choice = choiceRepo.save(choice);
        log.info("Move recorded: gameId={}, player={}, value={}, result={}, points={}",
                game.getId(), player.getUsername(), value, result, points);
        return choice;
    }

    @Transactional
    public Choice recordValueMove(Game game, Player player, Round round,
                                  String value, String result, int points) {
        return recordMove(game, player, round, value, null, result, points);
    }

    // ── Turn advancement ────────────────────────────────────────────────

    @Transactional
    public void advanceTurn(Game game) {
        List<Player> players = game.getPlayers();
        if (players.size() <= 1) return;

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
    }

    // ── Queries ─────────────────────────────────────────────────────────

    public List<Choice> getGameMoves(Long gameId) {
        return choiceRepo.findByGameId(gameId);
    }

    public List<Choice> getPlayerMoves(Long gameId, Long playerId) {
        return choiceRepo.findByGameIdAndPlayerId(gameId, playerId);
    }

    public List<Choice> getRoundMoves(Long gameId, Long roundId) {
        return choiceRepo.findByGameIdAndRoundId(gameId, roundId);
    }

    public int getPlayerTotalPoints(Long gameId, Long playerId) {
        return choiceRepo.findByGameIdAndPlayerId(gameId, playerId).stream()
                .mapToInt(c -> c.getPoints() != null ? c.getPoints() : 0)
                .sum();
    }
}
