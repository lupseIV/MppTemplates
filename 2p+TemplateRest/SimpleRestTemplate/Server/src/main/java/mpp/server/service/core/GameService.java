package mpp.server.service.core;

import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.model.Player;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Game lifecycle — create, join, start, finish.
 * All state lives in the Game entity. No in-memory maps.
 */
@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;

    public GameService(GameRepository gameRepo, PlayerRepository playerRepo) {
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    // ── Create ──────────────────────────────────────────────────────────

    @Transactional
    public Game createGame(Integer totalRounds) {
        Game game = Game.builder()
                .status(GameStatus.WAITING)
                .totalRounds(totalRounds)
                .currentRound(1)
                .build();
        game = gameRepo.save(game);
        log.info("Game created: id={}, totalRounds={}", game.getId(), totalRounds);
        return game;
    }

    // ── Join ────────────────────────────────────────────────────────────

    @Transactional
    public Game joinGame(Long gameId, String alias, int requiredPlayers) {
        Game game = getGame(gameId);

        if (game.getStatus() != GameStatus.WAITING) {
            throw new RuntimeException("Game is not in WAITING state");
        }

        Player player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        boolean alreadyJoined = game.getPlayers().stream()
                .anyMatch(p -> p.getUsername().equals(alias));
        if (alreadyJoined) {
            throw new RuntimeException("Player already joined: " + alias);
        }

        game.getPlayers().add(player);

        if (game.getPlayer1() == null) {
            game.setPlayer1(player);
        } else if (game.getPlayer2() == null) {
            game.setPlayer2(player);
        }

        log.info("Player joined: gameId={}, alias={}, count={}/{}", gameId, alias,
                game.getPlayers().size(), requiredPlayers);

        if (game.getPlayers().size() >= requiredPlayers) {
            game.setStatus(GameStatus.IN_PROGRESS);
            game.setStartedAt(LocalDateTime.now());
            game.setCurrentTurn(game.getPlayers().get(0).getUsername());
            log.info("Game started: id={}", gameId);
        }

        gameRepo.update(game);
        return game;
    }

    // ── Finish ──────────────────────────────────────────────────────────

    @Transactional
    public Game finishGame(Long gameId, String winner) {
        Game game = getGame(gameId);
        game.setWinner(winner);
        game.finish();
        gameRepo.update(game);
        log.info("Game finished: id={}, winner={}", gameId, winner);
        return game;
    }

    // ── Query ───────────────────────────────────────────────────────────

    public Game getGame(Long gameId) {
        return gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
    }

    public List<Game> getGamesByStatus(GameStatus status) {
        return gameRepo.findByStatus(status);
    }

    public List<Game> getWaitingGames() {
        return gameRepo.findByStatus(GameStatus.WAITING);
    }

    public Player getPlayer(String alias) {
        return playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));
    }
}
