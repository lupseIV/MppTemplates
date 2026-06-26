package mpp.server.service;

import mpp.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final int REQUIRED_PLAYERS = 1;       // 1 = single-player, 2+ = multiplayer
    private static final int BOARD_SIZE = 4;              // grid NxN (set to 0 if no grid)
    private static final int TOTAL_ROUNDS = 3;            // 1 if no rounds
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

    // ── Active WebSocket connections: sessionId → alias ──────────────────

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

    public void registerSession(String sessionId, String alias) {
        activeWebSockets.put(sessionId, alias);
        log.info("WebSocket connected: session={}, alias={}", sessionId, alias);
    }

    public void removeSession(String sessionId) {
        String alias = activeWebSockets.remove(sessionId);
        log.info("WebSocket disconnected: session={}, alias={}", sessionId, alias);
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
     * Pattern D (server deals hand):
     *   For each player, call configService.dealToPlayer(game, items, alias)
     *   then broadcast the dealt items to that player only via sendToPlayer().
     *
     * Examples:
     *   Barcute:  configService.addPositions(game, boatCoords, "boat", null)
     *   Letters:  configService.dealToPlayerWithValues(game, letters, values, alias)
     *   Groapa:   configService.addPositions(game, pitCoords, "pit", null)
     *   Indiciu:  configService.addPosition(game, r, c, "clue", "Mergi la usa 4!")
     *   Memory:   configService.addItems(game, shuffledWords, "server")
     */
    private void setupGame(Game game) {
        // Init rounds if using multi-round
        if (TOTAL_ROUNDS > 1) {
            roundService.initFirstRound(game);
        }

        // TODO: add your config here

        // ── Pattern D example: deal letters to player ──
        // List<String> letters = List.of("A", "B", "C", "D");
        // List<Integer> values = List.of(5, 3, 8, 2);
        // for (Player p : game.getPlayers()) {
        //     List<ConfigItem> dealt = configService.dealToPlayerWithValues(
        //             game, letters, values, p.getUsername());
        //     sendToPlayer(p.getUsername(), "HAND_DEALT", dealt);
        // }
        configService.addPosition(game, 0, 0, "server", "15");
        configService.addPosition(game, 1, 0, "server", "20");
        configService.addPosition(game, 2, 0, "server", "3");
        configService.addPosition(game, 3, 0, "server", "12");
        configService.addPosition(game, 4, 0, "server", "30");

        log.info("Game layout loaded with 5 financial tile configurations.");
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
        // 1. Roll a random integer n between 1 and 3
        int diceRoll = (int) (Math.random() * 3) + 1;

        // 2. Determine previous position using Choice history
        List<Choice> previousMoves = moveService.getPlayerMoves(gameId, player.getId());
        int currentTileIndex = -1; // "positioned before the first position" (-1)
        int currentWalletBalance = 50; // Starting capital balance

        if (!previousMoves.isEmpty()) {
            Choice lastMove = previousMoves.get(previousMoves.size() - 1);
            currentTileIndex = lastMove.getRow(); // tracking index via the 'row' property
            // The current wallet balance is carried over from the result of the previous choice
            currentWalletBalance = lastMove.getPoints();
        }

        // 3. Compute new target index
        int nextTileIndex = currentTileIndex + diceRoll;
        String moveResultStatus = "";
        int pointAdjustment = 0;

        // Check if the move crossed or exceeded the board bounds (passed tile index 4)
        if (nextTileIndex >= BOARD_SIZE) {
            currentWalletBalance += 5; // Receives 5 lei from the server
            nextTileIndex = nextTileIndex % BOARD_SIZE; // Wraps back around the starting line
        }

        // Determine board costs by looking up target config position label
        final int finalNextIndex = nextTileIndex;
        Position targetTileConfig = configService.getAllPositions(gameId).stream()
                .filter(p -> p.getRow() == finalNextIndex)
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Config tile index missing"));

        int tileCost = Integer.parseInt(targetTileConfig.getLabel());

        // Check if tile has already been visited by this player in past moves
        boolean tileAlreadyVisited = previousMoves.stream()
                .anyMatch(c -> c.getRow() == finalNextIndex);

        if (!tileAlreadyVisited) {
            // First visit: Pay server tile cost
            currentWalletBalance -= tileCost;
            moveResultStatus = "OCCUPIED_NEW";
        } else {
            // Already visited: Balance remains untouched
            moveResultStatus = "VISITED_AGAIN";
        }

        String message = String.format("Rolled: %d. Landed on index: %d.", diceRoll, nextTileIndex);
        boolean gameOver = false;

        // Persist choice entry: We store current overall balance inside 'points' field
        Choice choice = moveService.recordMove(
                game, player, round,
                nextTileIndex, 0,          // using row field for tile index
                String.valueOf(diceRoll),  // value stores dice outcome
                null,
                moveResultStatus,
                currentWalletBalance       // total running money stored here
        );

        // Progress through game rounds
        if (TOTAL_ROUNDS > 1) {
            // advanceRound returns true if the 3rd round has completed
            gameOver = roundService.advanceRound(game);
        }

        if (gameOver) {
            gameService.finishGame(gameId, alias);
            broadcast("GAME_OVER", new GameOverDto(gameId, alias, currentWalletBalance));
        } else {
            broadcast("MOVE_MADE", new MoveResultDto(
                    gameId, alias, nextTileIndex, 0, String.valueOf(diceRoll), moveResultStatus,
                    currentWalletBalance, message, game.getCurrentTurn(), game.getCurrentRound()));
        }

        return new MoveResultDto(gameId, alias, nextTileIndex, 0, String.valueOf(diceRoll),
                moveResultStatus, currentWalletBalance, message, game.getCurrentTurn(), game.getCurrentRound());
        // ── YOUR LOGIC END ──────────────────────────────────────────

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
