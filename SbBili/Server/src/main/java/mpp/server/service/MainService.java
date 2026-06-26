package mpp.server.service;

import mpp.model.*;
import mpp.server.DataInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);
    private static final Random random = new Random();

    // ── Subject constants ───────────────────────────────────────────
    private static final int REQUIRED_PLAYERS = 2;
    private static final boolean NEEDS_CONFIG = true;
    private static final boolean SIMULTANEOUS_MODE = false;

    // ── Services ────────────────────────────────────────────────────
    private final GameService gameService;
    private final MoveService moveService;
    private final RoundService roundService;
    private final ConfigService configService;
    private final StatsService statsService;
    private final SimpMessagingTemplate messagingTemplate;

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

    // ── WebSocket tracking ──────────────────────────────────────────

    public void registerUserActive(String alias) {
        activeWebSockets.put(alias, alias);
    }

    public void removeUserActive(String alias) {
        activeWebSockets.remove(alias);
    }

    public Set<String> getConnectedUsers() {
        return Set.copyOf(activeWebSockets.values());
    }

    // ══════════════════════════════════════════════════════════════════
    //  CREATE + JOIN
    // ══════════════════════════════════════════════════════════════════

    @Transactional
    public Game createGame() {
        int N = REQUIRED_PLAYERS;
        return gameService.createGame(2 * N, N, null);
    }

    @Transactional
    public Game joinGame(Long gameId, String alias) {
        Game game = gameService.joinGame(gameId, alias, REQUIRED_PLAYERS, NEEDS_CONFIG);

        if (game.getStatus() == GameStatus.CONFIGURING) {
            // N-th player joined → generate 3 random configs → broadcast
            int N = game.getPlayers().size();
            int trackSize = 2 * N;
            List<List<Map<String, Object>>> threeConfigs = pickRandomConfigs(trackSize, 3);

            int chooserIndex = N / 2; // al (N div 2)-lea jucator (1-indexed → 0-indexed = N/2 - 1)
            String chooserAlias = game.getPlayers().get(chooserIndex - 1).getUsername();

            List<String> playerNames = game.getPlayers().stream()
                    .map(Player::getUsername).toList();

            broadcast("GAME_SETUP", Map.of(
                    "gameId", game.getId(),
                    "configurations", threeConfigs,
                    "chooserAlias", chooserAlias,
                    "players", playerNames
            ));
        } else {
            broadcast("PLAYER_JOINED", Map.of(
                    "alias", alias,
                    "gameId", game.getId(),
                    "playersJoined", game.getPlayers().size(),
                    "playersRequired", REQUIRED_PLAYERS
            ));
        }

        return game;
    }

    /**
     * Pick 3 random configs from seed DB that have exactly trackSize items.
     */
    private List<List<Map<String, Object>>> pickRandomConfigs(int trackSize, int count) {
        // Find the seed game (status=CANCELLED, boardSize=0)
        List<Game> seedGames = gameService.getGamesByStatus(GameStatus.CANCELLED);
        if (seedGames.isEmpty()) {
            throw new RuntimeException("No seed configurations in database");
        }
        Long seedGameId = seedGames.get(0).getId();

        List<ConfigItem> allItems = configService.getAllItems(seedGameId);

        // Group by owner
        Map<String, List<ConfigItem>> groups = allItems.stream()
                .collect(Collectors.groupingBy(ConfigItem::getOwner));

        // Filter groups with exactly trackSize items
        List<List<ConfigItem>> matching = groups.values().stream()
                .filter(items -> items.size() == trackSize)
                .collect(Collectors.toList());

        if (matching.size() < count) {
            throw new RuntimeException("Not enough configurations for " + trackSize +
                    " positions. Found " + matching.size() + ", need " + count);
        }

        Collections.shuffle(matching, random);
        List<List<Map<String, Object>>> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            List<ConfigItem> cfg = matching.get(i);
            cfg.sort(Comparator.comparingInt(ConfigItem::getOrder));
            List<Map<String, Object>> cfgData = cfg.stream()
                    .map(ci -> Map.<String, Object>of(
                            "value", ci.getValue(),
                            "numericValue", ci.getNumericValue(),
                            "order", ci.getOrder()
                    )).toList();
            result.add(cfgData);
        }
        return result;
    }

    // ══════════════════════════════════════════════════════════════════
    //  CONFIG SELECTION (Cerinta 2)
    // ══════════════════════════════════════════════════════════════════

    @Transactional
    public Game selectConfig(Long gameId, String alias, int configIndex,
                             List<Map<String, Object>> selectedConfig) {
        Game game = gameService.getGame(gameId);
        if (game.getStatus() != GameStatus.CONFIGURING) {
            throw new RuntimeException("Game is not in CONFIGURING state");
        }

        // Verify this is the chooser (N div 2)
        int N = game.getPlayers().size();
        int chooserIdx = N / 2;
        String expectedChooser = game.getPlayers().get(chooserIdx - 1).getUsername();
        if (!alias.equals(expectedChooser)) {
            throw new RuntimeException("Only " + expectedChooser + " can choose the configuration");
        }

        // Store the selected config as "track" items on this game
        List<String> values = new ArrayList<>();
        List<Integer> numericValues = new ArrayList<>();
        for (Map<String, Object> item : selectedConfig) {
            values.add(String.valueOf(item.get("value")));
            Object nv = item.get("numericValue");
            numericValues.add(nv instanceof Number ? ((Number) nv).intValue() : Integer.parseInt(String.valueOf(nv)));
        }
        configService.addItemsWithValues(game, values, numericValues, "track");

        // Transition to IN_PROGRESS
        game = gameService.startAfterConfig(gameId);
        setupGame(game);

        // Broadcast selected config + game started
        broadcast("CONFIG_SELECTED", Map.of(
                "gameId", gameId,
                "config", selectedConfig
        ));
        broadcast("GAME_STARTED", Map.of(
                "gameId", gameId,
                "currentTurn", game.getCurrentTurn(),
                "players", game.getPlayers().stream().map(Player::getUsername).toList(),
                "totalRounds", game.getTotalRounds()
        ));

        return game;
    }

    // ══════════════════════════════════════════════════════════════════
    //  SETUP
    // ══════════════════════════════════════════════════════════════════

    private void setupGame(Game game) {
        if (game.getTotalRounds() > 1) {
            roundService.initFirstRound(game);
        }
    }

    // ══════════════════════════════════════════════════════════════════
    //  PROCESS MOVE (Cerinta 3 — Generare numar)
    // ══════════════════════════════════════════════════════════════════

    @Transactional
    public MoveResultDto processMove(Long gameId, String alias,
                                     Integer row, Integer col, String value) {
        Game game = gameService.getGame(gameId);
        Player player = gameService.getPlayer(alias);
        Round round = game.getTotalRounds() > 1 ? roundService.getCurrentRound(game) : null;
        Long roundId = round != null ? round.getId() : null;

        // Validate turn
        moveService.validateTurn(game, alias, SIMULTANEOUS_MODE, roundId);

        int N = game.getPlayers().size();
        int trackSize = 2 * N;

        // Generate random Y (1 to 2*N)
        int Y = random.nextInt(trackSize) + 1;

        // Get current position (-1 = before start)
        int currentPos = getPlayerPosition(gameId, player.getId());

        // Calculate new position
        int rawPos;
        int bonus = 0;
        if (currentPos == -1) {
            rawPos = Y - 1; // first move: land on position Y-1 (0-indexed)
        } else {
            rawPos = currentPos + Y;
        }

        int newPos = rawPos;
        if (rawPos >= trackSize) {
            newPos = rawPos % trackSize;
            bonus = 10; // passed start
        }

        // Get track values
        List<ConfigItem> track = configService.getItems(gameId, "track");
        track.sort(Comparator.comparingInt(ConfigItem::getOrder));
        int posValue = track.get(newPos).getNumericValue();

        // Check if position is occupied
        int points;
        String result;
        String message;
        String occupiedBy = null;

        String occupant = getPlayerAtPosition(game, newPos, alias);
        if (occupant != null) {
            // Position occupied: give half to occupant
            int halfValue = posValue / 2;
            points = -halfValue + bonus;
            result = "OCCUPIED";
            occupiedBy = occupant;
            message = "Pozitie ocupata de " + occupant + ". Dai " + halfValue + " puncte.";
            if (bonus > 0) message += " Bonus trecere start: +10.";

            // Record bonus points for the occupant
            Player occupantPlayer = gameService.getPlayer(occupant);
            moveService.recordMove(game, occupantPlayer, null,
                    newPos, null, "received", null, "RECEIVED", halfValue);
        } else {
            // Free position: gain value
            points = posValue + bonus;
            result = "FREE";
            message = "Pozitie libera! +" + posValue + " puncte.";
            if (bonus > 0) message += " Bonus trecere start: +10.";
        }

        // Record the move
        Choice choice = moveService.recordMove(game, player, round,
                newPos, null, String.valueOf(Y), null, result, points);

        // Advance turn
        moveService.advanceTurn(game);

        // Check if round ended (all players moved this round)
        boolean roundEnded = false;
        boolean gameOver = false;

        if (moveService.haveAllPlayersMoved(game, roundId)) {
            roundEnded = true;
            if (game.getTotalRounds() > 1) {
                boolean lastRound = roundService.advanceRound(game);
                if (lastRound) {
                    gameOver = true;
                }
            }
            // Reset turn to first player for next round
            if (!gameOver) {
                game.setCurrentTurn(game.getPlayers().get(0).getUsername());
            }
        }

        // Build move result
        MoveResultDto moveResult = new MoveResultDto(
                gameId, alias, newPos, null, String.valueOf(Y),
                result, points, message,
                game.getCurrentTurn(), game.getCurrentRound(),
                Y, posValue, occupiedBy, bonus
        );

        if (gameOver) {
            handleGameOver(game);
        } else {
            broadcast("MOVE_MADE", moveResult);
            if (roundEnded) {
                broadcast("ROUND_ENDED", Map.of(
                        "gameId", gameId,
                        "roundNumber", game.getCurrentRound() - 1,
                        "nextRound", game.getCurrentRound()
                ));
            }
        }

        return moveResult;
    }

    private void handleGameOver(Game game) {
        // Calculate total points for each player
        Map<String, Integer> playerScores = new LinkedHashMap<>();
        for (Player p : game.getPlayers()) {
            int total = moveService.getPlayerTotalPoints(game.getId(), p.getId());
            playerScores.put(p.getUsername(), total);
        }

        // Find winner(s) = max score
        int maxScore = playerScores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> winners = playerScores.entrySet().stream()
                .filter(e -> e.getValue() == maxScore)
                .map(Map.Entry::getKey)
                .toList();

        String winnerStr = String.join(", ", winners);
        gameService.finishGame(game.getId(), winnerStr);

        // Calculate rounds won per player
        Map<String, List<Integer>> roundsWon = new LinkedHashMap<>();
        for (Player p : game.getPlayers()) {
            roundsWon.put(p.getUsername(), new ArrayList<>());
        }

        // For each round, find who got the most points
        List<Round> allRounds = roundService.getAllRounds(game.getId());
        for (Round r : allRounds) {
            String roundWinner = null;
            int maxRoundPts = Integer.MIN_VALUE;
            for (Player p : game.getPlayers()) {
                int pts = roundService.getRoundPoints(game.getId(), p.getId(), r.getId());
                if (pts > maxRoundPts) {
                    maxRoundPts = pts;
                    roundWinner = p.getUsername();
                }
            }
            if (roundWinner != null) {
                roundsWon.get(roundWinner).add(r.getRoundNumber());
            }
        }

        broadcast("GAME_OVER", Map.of(
                "gameId", game.getId(),
                "winners", winners,
                "totalPoints", maxScore,
                "playerScores", playerScores,
                "roundsWon", roundsWon
        ));
    }

    // ── Position helpers ────────────────────────────────────────────

    private int getPlayerPosition(Long gameId, Long playerId) {
        List<Choice> choices = moveService.getPlayerMoves(gameId, playerId);
        // Filter out "RECEIVED" entries
        List<Choice> moves = choices.stream()
                .filter(c -> !"RECEIVED".equals(c.getResult()))
                .toList();
        if (moves.isEmpty()) return -1;
        return moves.get(moves.size() - 1).getRow();
    }

    private String getPlayerAtPosition(Game game, int position, String excludeAlias) {
        for (Player p : game.getPlayers()) {
            if (p.getUsername().equals(excludeAlias)) continue;
            if (getPlayerPosition(game.getId(), p.getId()) == position) {
                return p.getUsername();
            }
        }
        return null;
    }

    // ══════════════════════════════════════════════════════════════════
    //  CONFIG CRUD — REST 2 (Cerinta 6)
    // ══════════════════════════════════════════════════════════════════

    @Transactional
    public Map<String, Object> addConfiguration(int numPlayers, List<Integer> values) {
        int expected = 2 * numPlayers;
        if (values.size() != expected) {
            throw new RuntimeException("Configuratia pentru " + numPlayers +
                    " jucatori trebuie sa aiba " + expected + " valori, dar s-au introdus " + values.size());
        }
        for (Integer v : values) {
            if (v == null || v <= 0) {
                throw new RuntimeException("Toate valorile trebuie sa fie numere naturale nenule");
            }
        }

        // Find seed game
        List<Game> seedGames = gameService.getGamesByStatus(GameStatus.CANCELLED);
        Game seedGame;
        if (seedGames.isEmpty()) {
            seedGame = Game.builder().status(GameStatus.CANCELLED).boardSize(0).totalRounds(0).build();
            seedGame = gameService.saveGame(seedGame);
        } else {
            seedGame = seedGames.get(0);
        }

        // Generate a new config name
        List<ConfigItem> allItems = configService.getAllItems(seedGame.getId());
        Set<String> existingOwners = allItems.stream()
                .map(ConfigItem::getOwner).collect(Collectors.toSet());
        int idx = existingOwners.size() + 1;
        String owner = "config_" + idx;
        while (existingOwners.contains(owner)) {
            idx++;
            owner = "config_" + idx;
        }

        List<String> strValues = values.stream().map(String::valueOf).toList();
        configService.addItemsWithValues(seedGame, strValues, values, owner);

        return Map.of(
                "message", "Configuratie adaugata cu succes",
                "configName", owner,
                "numPlayers", numPlayers,
                "values", values
        );
    }

    // ══════════════════════════════════════════════════════════════════
    //  STATS — REST 1 (Cerinta 5)
    // ══════════════════════════════════════════════════════════════════

    public List<Map<String, Object>> getPlayerGamesWithMinPoints(String alias, int minPoints) {
        List<StatsService.GameSummaryDto> allGames = statsService.getPlayerGames(alias);
        List<Map<String, Object>> result = new ArrayList<>();

        for (StatsService.GameSummaryDto g : allGames) {
            if (g.totalPoints() >= minPoints) {
                // Get round details
                Player player = gameService.getPlayer(alias);
                List<StatsService.RoundDto> rounds = statsService.getGameRounds(g.gameId(), player.getId());

                List<Map<String, Object>> roundData = new ArrayList<>();
                for (StatsService.RoundDto r : rounds) {
                    // Find the last position in this round (from choices)
                    int position = -1;
                    int roundPoints = r.points();
                    for (StatsService.ChoiceDto c : r.choices()) {
                        if (c.row() >= 0) position = c.row();
                    }
                    roundData.add(Map.of(
                            "roundNumber", r.roundNumber(),
                            "position", position,
                            "points", roundPoints
                    ));
                }

                result.add(Map.of(
                        "gameId", g.gameId(),
                        "totalPoints", g.totalPoints(),
                        "winner", g.winner() != null ? g.winner() : "",
                        "won", g.won(),
                        "numRounds", roundData.size(),
                        "rounds", roundData
                ));
            }
        }
        return result;
    }

    // ══════════════════════════════════════════════════════════════════
    //  QUERIES
    // ══════════════════════════════════════════════════════════════════

    public Game getGame(Long gameId) {
        return gameService.getGame(gameId);
    }

    public List<Game> getWaitingGames() {
        return gameService.getWaitingGames();
    }

    // ══════════════════════════════════════════════════════════════════
    //  DTOs
    // ══════════════════════════════════════════════════════════════════

    public record MoveResultDto(
            Long gameId, String alias, Integer row, Integer col,
            String value, String result, int points, String message,
            String nextTurn, int currentRound,
            int diceValue, int positionValue, String occupiedBy, int bonus
    ) {}

    public record GameOverDto(
            Long gameId, String winner, int totalPoints
    ) {}

    // ══════════════════════════════════════════════════════════════════
    //  BROADCAST
    // ══════════════════════════════════════════════════════════════════

    private void broadcast(String type, Object data) {
        messagingTemplate.convertAndSend("/topic/updates",
                Map.of("type", type, "data", data));
    }

    private void sendToPlayer(String alias, String type, Object data) {
        messagingTemplate.convertAndSend("/topic/updates/" + alias,
                Map.of("type", type, "data", data));
    }
}
