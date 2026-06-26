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
 *
 * Adapt per subject:
 *   - createGame(): set boardSize, totalRounds
 *   - joinGame(): change requiredPlayers (1 for single-player, 2+ for multiplayer)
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

    /**
     * Create a new game with the given settings.
     * Returns the persisted Game entity.
     */
    @Transactional
    public Game createGame(Integer boardSize, Integer totalRounds) {
        return createGame(boardSize, totalRounds, null);
    }

    /**
     * Create a new game with maxAttempts (for attempt-based games).
     */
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
        log.info("Game created: id={}, boardSize={}, totalRounds={}, maxAttempts={}",
                game.getId(), boardSize, totalRounds, maxAttempts);
        return game;
    }

    // ── Join ────────────────────────────────────────────────────────────

    /**
     * Player joins a game. Auto-starts when full.
     * For games that don't need a config phase before starting.
     */
    @Transactional
    public Game joinGame(Long gameId, String alias, int requiredPlayers) {
        return joinGame(gameId, alias, requiredPlayers, false);
    }

    /**
     * Player joins a game. Validates alias against DB.
     * When enough players join:
     *   - needsConfig=false → goes directly to IN_PROGRESS
     *   - needsConfig=true  → goes to CONFIGURING (players submit config first)
     *
     * @param gameId           the game to join
     * @param alias            player username (must exist in DB)
     * @param requiredPlayers  how many players needed (1 = single-player)
     * @param needsConfig      true if players must submit config before gameplay
     * @return the updated Game entity
     */
    @Transactional
    public Game joinGame(Long gameId, String alias, int requiredPlayers, boolean needsConfig) {
        Game game = getGame(gameId);

        if (game.getStatus() != GameStatus.WAITING) {
            throw new RuntimeException("Game is not in WAITING state");
        }

        Player player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));

        // Check not already joined
        boolean alreadyJoined = game.getPlayers().stream()
                .anyMatch(p -> p.getUsername().equals(alias));
        if (alreadyJoined) {
            throw new RuntimeException("Player already joined: " + alias);
        }

        game.getPlayers().add(player);

        // Set player1/player2 shortcuts
        if (game.getPlayer1() == null) {
            game.setPlayer1(player);
        } else if (game.getPlayer2() == null) {
            game.setPlayer2(player);
        }

        log.info("Player joined: gameId={}, alias={}, count={}/{}", gameId, alias,
                game.getPlayers().size(), requiredPlayers);

        // When enough players joined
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

    // ── Config phase → Start ────────────────────────────────────────────

    /**
     * Transition from CONFIGURING → IN_PROGRESS.
     * Call this after all players have submitted their config
     * (e.g. boat placements in Barcute, plane positions in Avioane).
     */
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

    // ── Finish ──────────────────────────────────────────────────────────

    /**
     * End a game, set winner and compute duration.
     */
    @Transactional
    public Game finishGame(Long gameId, String winner) {
        Game game = getGame(gameId);
        game.setWinner(winner);
        game.finish(); // sets finishedAt, status=FINISHED, duration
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

    public List<Game> getFinishedGames() {
        return gameRepo.findByStatus(GameStatus.FINISHED);
    }

    /**
     * Find the Player entity for a given alias.
     * Useful when building Choice entities.
     */
    public Player getPlayer(String alias) {
        return playerRepo.findByUsername(alias)
                .orElseThrow(() -> new RuntimeException("Player not found: " + alias));
    }
}
