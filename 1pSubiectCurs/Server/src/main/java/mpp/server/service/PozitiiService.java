package mpp.server.service;

import mpp.model.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class PozitiiService {

    private static final int BOARD_SIZE = 5;
    private static final int MAX_MOVES = 3;
    private static final int START_MONEY = 50;
    private static final int PASS_START_BONUS = 5;

    private final GameService gameService;
    private final MoveService moveService;
    private final ConfigService configService;
    private final StatsService statsService;
    private final SimpMessagingTemplate messagingTemplate;
    private final Random random = new Random();

    private final Map<String, String> activeWebSockets = new ConcurrentHashMap<>();

    public PozitiiService(GameService gameService, MoveService moveService,
                          ConfigService configService, StatsService statsService,
                          SimpMessagingTemplate messagingTemplate) {
        this.gameService = gameService;
        this.moveService = moveService;
        this.configService = configService;
        this.statsService = statsService;
        this.messagingTemplate = messagingTemplate;
    }

    // ── WebSocket ───────────────────────────────────────────────────────

    public void registerSession(String sessionId, String alias) {
        activeWebSockets.put(sessionId, alias);
    }

    public void removeSession(String sessionId) {
        activeWebSockets.remove(sessionId);
    }

    // ── Start game ──────────────────────────────────────────────────────

    @Transactional
    public StartResponse startGame(String alias) {
        Game game = gameService.createGame(BOARD_SIZE, 1, MAX_MOVES);
        game = gameService.joinGame(game.getId(), alias, 1);

        // Pick random config template (CANCELLED games hold templates)
        List<Game> templates = gameService.getGamesByStatus(GameStatus.CANCELLED);
        if (templates.isEmpty()) {
            throw new RuntimeException("No config templates in DB. Add one via REST 2 first.");
        }
        Game template = templates.get(random.nextInt(templates.size()));
        List<ConfigItem> templateItems = configService.getAllItems(template.getId());

        // Copy template values to this game
        List<String> names = templateItems.stream().map(ConfigItem::getValue).toList();
        List<Integer> values = templateItems.stream().map(ConfigItem::getNumericValue).toList();
        configService.addItemsWithValues(game, names, values, "server");

        List<PositionInfo> positions = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            positions.add(new PositionInfo(i, values.get(i)));
        }

        return new StartResponse(game.getId(), alias, START_MONEY, positions);
    }

    // ── Generate number (1 move) ────────────────────────────────────────

    @Transactional
    public GenerateResponse generate(Long gameId, String alias) {
        Game game = gameService.getGame(gameId);
        Player player = gameService.getPlayer(alias);

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new RuntimeException("Game is not in progress");
        }

        int attempts = moveService.getAttemptCount(gameId, player.getId());
        if (attempts >= MAX_MOVES) {
            throw new RuntimeException("All 3 moves already used");
        }

        // Current position: -1 = before start
        List<Choice> previousMoves = moveService.getPlayerMoves(gameId, player.getId());
        int currentPos = previousMoves.isEmpty() ? -1
                : previousMoves.get(previousMoves.size() - 1).getCol();

        Set<Integer> visited = previousMoves.stream()
                .map(Choice::getCol).collect(Collectors.toSet());

        // Random 1–3
        int roll = random.nextInt(3) + 1;
        int rawNewPos = currentPos + roll;
        boolean passedStart = rawNewPos >= BOARD_SIZE;
        int newPos = passedStart ? rawNewPos % BOARD_SIZE : rawNewPos;

        // Position value from config
        List<ConfigItem> items = configService.getAllItems(gameId);
        int posValue = items.get(newPos).getNumericValue();

        // Money delta
        int moneyDelta = 0;
        String result;

        if (passedStart) {
            moneyDelta += PASS_START_BONUS;
        }

        if (visited.contains(newPos)) {
            result = "VISITED";
        } else {
            result = "PAID";
            moneyDelta -= posValue;
        }

        // Record: col=position, value=roll, points=moneyDelta
        moveService.recordMove(game, player, null,
                null, newPos, String.valueOf(roll), null, result, moneyDelta);

        int totalMoney = START_MONEY + moveService.getPlayerTotalPoints(gameId, player.getId());
        boolean gameOver = (attempts + 1) >= MAX_MOVES;

        if (gameOver) {
            gameService.finishGame(gameId, alias);
            broadcast("GAME_OVER", new GameOverInfo(gameId, alias, totalMoney));
        }

        return new GenerateResponse(roll, newPos, result, passedStart,
                moneyDelta, totalMoney, attempts + 1, gameOver);
    }

    // ── Leaderboard ─────────────────────────────────────────────────────

    public List<LeaderboardEntry> getLeaderboard() {
        return gameService.getFinishedGames().stream()
                .map(g -> {
                    String alias = g.getWinner();
                    Long playerId = g.getPlayers().stream()
                            .filter(p -> p.getUsername().equals(alias))
                            .map(Player::getId).findFirst().orElse(null);
                    int money = playerId != null
                            ? START_MONEY + moveService.getPlayerTotalPoints(g.getId(), playerId)
                            : START_MONEY;
                    return new LeaderboardEntry(alias, g.getStartedAt().toString(), money);
                })
                .sorted(Comparator.comparingInt(LeaderboardEntry::money).reversed())
                .toList();
    }

    // ── REST 1 ──────────────────────────────────────────────────────────

    public List<StatsService.GameSummaryDto> getPlayerGames(String alias) {
        return statsService.getPlayerGames(alias);
    }

    // ── REST 2: add config template ─────────────────────────────────────

    @Transactional
    public void addConfigTemplate(List<Integer> values) {
        if (values.size() != BOARD_SIZE) {
            throw new RuntimeException("Config must have exactly 5 position values");
        }
        Game template = gameService.createGame(BOARD_SIZE, 1, null);
        template.setStatus(GameStatus.CANCELLED);

        List<String> names = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            names.add("Pos" + (i + 1));
        }
        configService.addItemsWithValues(template, names, values, "server");
    }

    // ── Broadcast ───────────────────────────────────────────────────────

    private void broadcast(String type, Object data) {
        messagingTemplate.convertAndSend("/topic/updates", Map.of("type", type, "data", data));
    }

    // ── Records ─────────────────────────────────────────────────────────

    public record PositionInfo(int index, int value) {}
    public record StartResponse(Long gameId, String alias, int money, List<PositionInfo> positions) {}
    public record GenerateResponse(int roll, int newPosition, String result, boolean passedStart,
                                   int moneyDelta, int totalMoney, int movesUsed, boolean gameOver) {}
    public record GameOverInfo(Long gameId, String alias, int totalMoney) {}
    public record LeaderboardEntry(String alias, String startedAt, int money) {}
}
