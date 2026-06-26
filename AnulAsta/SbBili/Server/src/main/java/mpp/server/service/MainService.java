package mpp.server.service;

import mpp.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * MAIN GAME SERVICE — copy this, rename, and fill in your game logic.
 *
 * This is the ONLY file you rewrite per subject.
 * All other core services stay untouched.
 *
 * The only in-memory map is activeWebSockets (connected users).
 * All game state lives in the database.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   1. Constants: REQUIRED_PLAYERS, BOARD_SIZE, TOTAL_ROUNDS, etc.
 *   2. setupGame()         → load/create config after join
 *   3. processMove()       → ★ YOUR GAME LOGIC ★
 *   4. REST 1/2 methods    → add validation, custom filters
 *
 * ── SUPPORTED PATTERNS ──────────────────────────────────────────
 *   A. Sequential turns     → SIMULTANEOUS_MODE = false (default)
 *   B. Simultaneous choices → SIMULTANEOUS_MODE = true
 *   C. Config before start  → NEEDS_CONFIG = true
 *   D. Server deals hand    → configService.dealToPlayer() in setupGame()
 *   E. Max attempts         → MAX_ATTEMPTS != null
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    // ── Subject-specific constants (CHANGE THESE) ───────────────────────

    @Value("${app.players}") private  int REQUIRED_PLAYERS;       // 1 = single-player, 2+ = multiplayer
    private static final int BOARD_SIZE = 0;              // grid NxN (set to 0 if no grid)
    @Value("${app.players}") private   int TOTAL_ROUNDS;            // 1 if no rounds
    private static final Integer MAX_ATTEMPTS = null;     // null = unlimited, 4 for Indiciu, 10 for Memory
    private static final boolean SIMULTANEOUS_MODE = false; // true for Razboi, TOM
    private static final boolean NEEDS_CONFIG = false;     // true for Barcute (boat placement), Avioane

    // ── Injected core services ──────────────────────────────────────────

    private final GameService gameService;
    private final MoveService moveService;
    private final RoundService roundService;
    private final ConfigService configService;
    private final StatsService statsService;
    private final SimpMessagingTemplate messagingTemplate;

    // ── Active WebSocket connections: alias → alias ──────────────────────

    private final Map<String, String> activeWebSockets = new ConcurrentHashMap<>();

    public MainService(GameService gameService,
                       MoveService moveService,
                       RoundService roundService,
                       ConfigService configService,
                       StatsService statsService,
                       SimpMessagingTemplate messagingTemplate) {
        this.gameService = gameService;
        this.moveService = moveService;
        this.roundService = roundService;
        this.configService = configService;
        this.statsService = statsService;
        this.messagingTemplate = messagingTemplate;
    }

    // ── WebSocket session tracking ──────────────────────────────────────

    public void registerUserActive(String alias) {
        activeWebSockets.put(alias, alias);
        log.info("WebSocket connected: alias={}", alias);
    }

    public void removeUserActive(String alias) {
        activeWebSockets.remove(alias);
        log.info("WebSocket disconnected: alias={}", alias);
    }

    public Set<String> getConnectedUsers() {
        return Set.copyOf(activeWebSockets.values());
    }

    // ══════════════════════════════════════════════════════════════════════
    //  CREATE + JOIN
    // ══════════════════════════════════════════════════════════════════════

    @Transactional
    public Game createGame() {
        return gameService.createGame(BOARD_SIZE, TOTAL_ROUNDS, MAX_ATTEMPTS);
    }

    @Transactional
    public Game joinGame(Long gameId, String alias) {
        Game game = gameService.joinGame(gameId, alias, REQUIRED_PLAYERS, NEEDS_CONFIG);

        if (game.getStatus() == GameStatus.IN_PROGRESS) {
            // No config needed → game started immediately
            setupGame(game);
            broadcast("GAME_STARTED", game.getId());
        } else if (game.getStatus() == GameStatus.CONFIGURING) {
            // Config needed → tell clients to submit their config
            broadcast("AWAITING_CONFIG", game.getId());
        } else {
            broadcast("PLAYER_JOINED", alias);
        }

        return game;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PATTERN C: Config-before-start (Barcute boat placement, Avioane)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Player submits their config (e.g. boat positions) during CONFIGURING phase.
     * When all players have submitted, transition to IN_PROGRESS.
     *
     * ★ CUSTOMIZE: what config each player submits + validation.
     */
    @Transactional
    public void submitPlayerConfig(Long gameId, String alias, List<int[]> positions) {
        Game game = gameService.getGame(gameId);
        if (game.getStatus() != GameStatus.CONFIGURING) {
            throw new RuntimeException("Game is not in CONFIGURING state");
        }

        // TODO: add subject-specific validation
        // Example Barcute: positions.size() == 3, must be adjacent
        configService.addPositions(game, positions, alias, null);

        broadcast("CONFIG_SUBMITTED", alias);

        // Check if all players have submitted config
        boolean allConfigured = true;
        for (Player p : game.getPlayers()) {
            if (configService.getPositions(gameId, p.getUsername()).isEmpty()) {
                allConfigured = false;
                break;
            }
        }

        if (allConfigured) {
            game = gameService.startAfterConfig(gameId);
            setupGame(game);
            broadcast("GAME_STARTED", game.getId());
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SETUP (called once when game starts)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * ★ CUSTOMIZE THIS — load/create initial configuration.
     *
     * Access seed data via (seed game always has id=1 if created first):
     *   Long seedId = 1L;
     *   List<ConfigItem> categories = configService.getItems(seedId, "categories");
     *   List<ConfigItem> answers = configService.getItems(seedId, "Tari");
     *
     * Use static helpers:
     *   DataInitializer.randomSubset(list, count)
     *   DataInitializer.randomValues(count, min, max)
     *   DataInitializer.randomPositions(gridSize, count)
     *   DataInitializer.randomLetter()
     *
     * Examples:
     *   TOM:      pick M+1 random categories, broadcast to all
     *   Mutari:   generate 3 configs of 2*N values, let player choose
     *   Barcute:  configService.addPositions(game, boatCoords, "boat", null)
     *   Groapa:   configService.addPositions(game, pitCoords, "pit", null)
     *   Letters:  configService.dealToPlayerWithValues(game, letters, values, alias)
     */
    private void setupGame(Game game) {
        // Init rounds if using multi-round
        if (TOTAL_ROUNDS > 1) {
            roundService.initFirstRound(game);
        }

        // TODO: add your config here
        // Long seedId = 1L; // seed game is always first created

        // ── Example: TOM — pick random categories + broadcast ──
        // List<ConfigItem> allCats = configService.getItems(seedId, "categories");
        // List<ConfigItem> picked = DataInitializer.randomSubset(allCats, REQUIRED_PLAYERS + 1);
        // List<String> categoryNames = picked.stream().map(ConfigItem::getValue).toList();
        // configService.addItems(game, categoryNames, "game_categories");
        // String firstLetter = DataInitializer.randomLetter();
        // roundService.getCurrentRound(game).setRoundData(firstLetter);
        // broadcast("GAME_SETUP", Map.of("categories", categoryNames, "letter", firstLetter));

        // ── Example: deal cards/values to each player ──
        // List<String> letters = List.of("A", "B", "C", "D");
        // List<Integer> values = List.of(5, 3, 8, 2);
        // for (Player p : game.getPlayers()) {
        //     List<ConfigItem> dealt = configService.dealToPlayerWithValues(
        //             game, letters, values, p.getUsername());
        //     sendToPlayer(p.getUsername(), "HAND_DEALT", dealt);
        // }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PROCESS MOVE — ★ YOUR GAME LOGIC ★
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Process a player's move. This is the method you rewrite for each subject.
     *
     * @param gameId the game
     * @param alias  who is making the move
     * @param row    grid row (null for non-grid games)
     * @param col    grid col (null for non-grid games)
     * @param value  text value (null for grid-only games)
     * @return a DTO describing what happened
     */
    @Transactional
    public MoveResultDto processMove(Long gameId, String alias,
                                     Integer row, Integer col, String value) {
        Game game = gameService.getGame(gameId);
        Player player = gameService.getPlayer(alias);
        Round round = TOTAL_ROUNDS > 1 ? roundService.getCurrentRound(game) : null;
        Long roundId = round != null ? round.getId() : null;

        // ── Validate turn ───────────────────────────────────────────
        moveService.validateTurn(game, alias, SIMULTANEOUS_MODE, roundId);

        // ── Check max attempts (Pattern E) ──────────────────────────
        if (moveService.hasReachedMaxAttempts(game, player.getId())) {
            throw new RuntimeException("Max attempts reached");
        }

        // ── YOUR LOGIC START ────────────────────────────────────────
        String result = "TODO";
        int points = 0;
        String message = "";
        boolean gameOver = false;

        // Example: Groapa
        // boolean isPit = game.hasPositionAt(row, col, "pit");
        // if (isPit) {
        //     result = "PIT"; points = 0; gameOver = true;
        // } else {
        //     result = "SAFE"; points = row + 1;
        //     gameOver = (row >= BOARD_SIZE - 1);
        // }

        // Example: Indiciu
        // boolean found = game.hasPositionAt(row, col, "clue");
        // if (found) {
        //     result = "CORRECT"; gameOver = true;
        //     message = game.getPositionsFor("clue").get(0).getLabel();
        // } else {
        //     double dist = euclidean(row, col, clueRow, clueCol);
        //     result = "WRONG"; message = String.format("%.2f", dist);
        //     // Check if max attempts reached after this move
        //     if (moveService.getAttemptCount(gameId, player.getId()) + 1 >= game.getMaxAttempts()) {
        //         gameOver = true;
        //     }
        // }
        // ── YOUR LOGIC END ──────────────────────────────────────────

        // Persist the move
        Choice choice = moveService.recordGridMove(game, player, round, row, col, result, points);

        // ── Pattern A: Sequential — advance turn ────────────────────
        if (!SIMULTANEOUS_MODE) {
            moveService.advanceTurn(game);
        }

        // ── Pattern B: Simultaneous — check if all players moved ────
        if (SIMULTANEOUS_MODE && moveService.haveAllPlayersMoved(game, roundId)) {
            // All players submitted → reveal results
            List<Choice> allMoves = moveService.getRoundMoves(gameId, roundId);
            broadcast("ROUND_REVEAL", allMoves);
            // Then advance round
            if (TOTAL_ROUNDS > 1) {
                boolean lastRound = roundService.advanceRound(game);
                if (lastRound) gameOver = true;
            }
        }

        // ── Handle round end (sequential multi-round) ───────────────
        if (!SIMULTANEOUS_MODE && TOTAL_ROUNDS > 1 && shouldEndRound(game, alias)) {
            boolean lastRound = roundService.advanceRound(game);
            if (lastRound) gameOver = true;
        }

        // ── Handle game over ────────────────────────────────────────
        if (gameOver) {
            int totalPts = moveService.getPlayerTotalPoints(gameId, player.getId());
            gameService.finishGame(gameId, alias);
            broadcast("GAME_OVER", new GameOverDto(gameId, alias, totalPts));
        } else {
            broadcast("MOVE_MADE", new MoveResultDto(
                    gameId, alias, row, col, value, result, points, message,
                    game.getCurrentTurn(), game.getCurrentRound()));
        }

        return new MoveResultDto(gameId, alias, row, col, value, result, points,
                message, game.getCurrentTurn(), game.getCurrentRound());
    }

    /**
     * Override this for round-end detection logic.
     * Default: round ends after every move (single-player, 1 move per round).
     * For multiplayer sequential: check if all players moved via moveService.haveAllPlayersMoved().
     */
    private boolean shouldEndRound(Game game, String alias) {
        Round round = roundService.getCurrentRound(game);
        Long roundId = round != null ? round.getId() : null;
        return moveService.haveAllPlayersMoved(game, roundId);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  DTOs (records only)
    // ══════════════════════════════════════════════════════════════════════

    public record MoveResultDto(
            Long gameId,
            String alias,
            Integer row,
            Integer col,
            String value,
            String result,
            int points,
            String message,
            String nextTurn,
            int currentRound
    ) {}

    public record GameOverDto(
            Long gameId,
            String winner,
            int totalPoints
    ) {}

    public record JoinResultDto(
            Long gameId,
            boolean started,
            int playersJoined,
            int playersRequired
    ) {}

    // ══════════════════════════════════════════════════════════════════════
    //  Game queries — used by GameController
    // ══════════════════════════════════════════════════════════════════════

    public Game getGame(Long gameId) {
        return gameService.getGame(gameId);
    }

    public List<Game> getWaitingGames() {
        return gameService.getWaitingGames();
    }

    // ══════════════════════════════════════════════════════════════════════
    //  REST 1 — delegate to StatsService
    // ══════════════════════════════════════════════════════════════════════

    public List<StatsService.GameSummaryDto> getPlayerGames(String alias) {
        return statsService.getPlayerGames(alias);
    }

    public List<StatsService.GameSummaryDto> getWonGames(String alias) {
        return statsService.getWonGames(alias);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  REST 2 — delegate to ConfigService (add validation here)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Add position config to a game.
     * ★ Add subject-specific validation before the call.
     */
    @Transactional
    public List<Position> addPositionConfig(Long gameId, List<int[]> coords,
                                            String owner, String label) {
        Game game = gameService.getGame(gameId);
        // TODO: validation (e.g. Barcute: 3 positions, must be adjacent)
        return configService.addPositions(game, coords, owner, label);
    }

    /**
     * Add item config to a game.
     * ★ Add subject-specific validation before the call.
     */
    @Transactional
    public List<ConfigItem> addItemConfig(Long gameId, List<String> values,
                                          List<Integer> numericValues, String owner) {
        Game game = gameService.getGame(gameId);
        // TODO: validation (e.g. Letter game: values 1-10, 4 letters)
        if (numericValues != null && !numericValues.isEmpty()) {
            return configService.addItemsWithValues(game, values, numericValues, owner);
        }
        return configService.addItems(game, values, owner);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Broadcast helpers
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Broadcast to all clients on /topic/updates.
     */
    private void broadcast(String type, Object data) {
        messagingTemplate.convertAndSend("/topic/updates",
                Map.of("type", type, "data", data));
    }

    /**
     * Send to a specific player on /topic/updates/{alias}.
     * Use for: dealing a hand, private info (your cards, your target).
     */
    private void sendToPlayer(String alias, String type, Object data) {
        messagingTemplate.convertAndSend("/topic/updates/" + alias,
                Map.of("type", type, "data", data));
    }
}
