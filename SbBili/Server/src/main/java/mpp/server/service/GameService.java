package mpp.server.service;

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

@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;

    public GameService(GameRepository gameRepo, PlayerRepository playerRepo) {
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    @Transactional
    public Game createGame(Integer boardSize, Integer totalRounds, Integer maxAttempts) {
        Game game = Game.builder()
                .status(GameStatus.WAITING)
                .boardSize(boardSize)
                .totalRounds(totalRounds)
                .maxAttempts(maxAttempts)
                .currentRound(1)
                .build();
        game = gameRepo.save(game);
        log.info("Game created: id={}, boardSize={}, totalRounds={}", game.getId(), boardSize, totalRounds);
        return game;
    }

    @Transactional
    public Game joinGame(Long gameId, String alias, int requiredPlayers, boolean needsConfig) {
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
            if (needsConfig) {
                game.setStatus(GameStatus.CONFIGURING);
                log.info("Game awaiting config: id={}", gameId);
            } else {
                game.setStatus(GameStatus.IN_PROGRESS);
                game.setStartedAt(LocalDateTime.now());
                game.setCurrentTurn(game.getPlayers().get(0).getUsername());
                log.info("Game started: id={}", gameId);
            }
        }

        gameRepo.update(game);
        return game;
    }

    @Transactional
    public Game startAfterConfig(Long gameId) {
        Game game = getGame(gameId);
        if (game.getStatus() != GameStatus.CONFIGURING) {
            throw new RuntimeException("Game is not in CONFIGURING state");
        }
        game.setStatus(GameStatus.IN_PROGRESS);
        game.setStartedAt(LocalDateTime.now());
        game.setCurrentTurn(game.getPlayers().get(0).getUsername());
        gameRepo.update(game);
        log.info("Game started after config: id={}", gameId);
        return game;
    }

    @Transactional
    public Game finishGame(Long gameId, String winner) {
        Game game = getGame(gameId);
        game.setWinner(winner);
        game.finish();
        gameRepo.update(game);
        log.info("Game finished: id={}, winner={}", gameId, winner);
        return game;
    }

    public Game getGame(Long gameId) {
        return gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
    }

    public List<Game> getWaitingGames() {
        return gameRepo.findByStatus(GameStatus.WAITING);
    }

    public List<Game> getFinishedGames() {
        return gameRepo.findByStatus(GameStatus.FINISHED);
    }

    public List<Game> getGamesByStatus(GameStatus status) {
        return gameRepo.findByStatus(status);
    }

    @Transactional
    public Game saveGame(Game game) {
        return gameRepo.save(game);
    }

    public Player getPlayer(String alias) {
        return playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));
    }
}
