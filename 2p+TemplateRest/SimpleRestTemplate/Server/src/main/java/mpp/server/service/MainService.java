package mpp.server.service;

import mpp.model.*;
import mpp.server.service.core.*;
import mpp.server.service.dto.Event;
import mpp.server.service.dto.EventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Main orchestrator — delegates subject-specific logic to GameLogic interface.
 *
 * Handles: game lifecycle, WebSocket tracking, event broadcasting.
 * All game state lives in the database via core services.
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final GameLogic gameLogic;
    private final GameService gameService;
    private final MoveService moveService;
    private final RoundService roundService;
    private final ConfigService configService;
    private final StatsService statsService;
    private final EventService eventService;

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public MainService(GameLogic gameLogic,
                       GameService gameService,
                       MoveService moveService,
                       RoundService roundService,
                       ConfigService configService,
                       StatsService statsService,
                       EventService eventService) {
        this.gameLogic = gameLogic;
        this.gameService = gameService;
        this.moveService = moveService;
        this.roundService = roundService;
        this.configService = configService;
        this.statsService = statsService;
        this.eventService = eventService;
    }

    // ── WebSocket session tracking ──────────────────────────────────────

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    public Set<String> getActiveUsers() {
        return Collections.unmodifiableSet(activeWebsocketUsers);
    }

    // ── Game lifecycle ──────────────────────────────────────────────────

    @Transactional
    public Game createGame(int totalRounds) {
        return gameService.createGame(totalRounds);
    }

    @Transactional
    public Game joinGame(Long gameId, String alias, int requiredPlayers) {
        Game game = gameService.joinGame(gameId, alias, requiredPlayers);

        // Broadcast player joined
        eventService.broadcast(new Event<>(EventType.PLAYER_JOINED, Map.of(
                "gameId", game.getId(),
                "alias", alias,
                "players", game.getPlayers().stream().map(Player::getUsername).toList(),
                "playerCount", game.getPlayers().size()
        )));

        // If game just started, run setup and broadcast
        if (game.getStatus() == GameStatus.IN_PROGRESS) {
            gameLogic.setupGame(game);

            eventService.broadcast(new Event<>(EventType.GAME_STARTED, Map.of(
                    "gameId", game.getId(),
                    "players", game.getPlayers().stream().map(Player::getUsername).toList(),
                    "currentTurn", game.getCurrentTurn() != null ? game.getCurrentTurn() : ""
            )));
        }

        return game;
    }

    @Transactional
    public Map<String, Object> processMove(Long gameId, String alias, Map<String, Object> moveData) {
        Game game = gameService.getGame(gameId);

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new RuntimeException("Game is not in progress");
        }

        // Delegate to subject-specific logic
        Map<String, Object> result = gameLogic.processMove(game, alias, moveData);

        // Broadcast the move result
        eventService.broadcast(new Event<>(EventType.MOVE_MADE, result));

        // Check game over
        if (gameLogic.isGameOver(game)) {
            String winner = gameLogic.determineWinner(game);
            gameService.finishGame(gameId, winner);

            // Compute final scores
            Map<String, Integer> scores = new LinkedHashMap<>();
            for (Player p : game.getPlayers()) {
                scores.put(p.getUsername(), moveService.getPlayerTotalPoints(gameId, p.getId()));
            }

            eventService.broadcast(new Event<>(EventType.GAME_OVER, Map.of(
                    "gameId", gameId,
                    "winner", winner != null ? winner : "draw",
                    "scores", scores
            )));
        }

        return result;
    }

    // ── State queries ───────────────────────────────────────────────────

    public Map<String, Object> getGameState(Long gameId, String alias) {
        Game game = gameService.getGame(gameId);
        return gameLogic.getPlayerView(game, alias);
    }

    public Map<String, Object> getRestData(Long gameId) {
        return gameLogic.getRestData(gameId);
    }

    public List<Game> getWaitingGames() {
        return gameService.getWaitingGames();
    }

    // ── Expose core services for GameLogic implementations ──────────────

    public GameService getGameService() { return gameService; }
    public MoveService getMoveService() { return moveService; }
    public RoundService getRoundService() { return roundService; }
    public ConfigService getConfigService() { return configService; }
    public StatsService getStatsService() { return statsService; }
    public EventService getEventService() { return eventService; }
}
