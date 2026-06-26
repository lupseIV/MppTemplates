package mpp.server.service;

import mpp.model.*;
import mpp.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;
    private final PositionRepository positionRepo;
    private final ChoiceRepository choiceRepo;
    private final SimpMessagingTemplate messagingTemplate;
    private final StatsService statsService;

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    // Matchmaking queue: players waiting to be paired
    private final ConcurrentLinkedQueue<WaitingPlayer> waitingQueue = new ConcurrentLinkedQueue<>();

    public MainService(GameRepository gameRepo,
                       PlayerRepository playerRepo,
                       PositionRepository positionRepo,
                       ChoiceRepository choiceRepo,
                       SimpMessagingTemplate messagingTemplate,
                       StatsService statsService) {
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
        this.positionRepo = positionRepo;
        this.choiceRepo = choiceRepo;
        this.messagingTemplate = messagingTemplate;
        this.statsService = statsService;
    }

    // ── WebSocket session tracking ──

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    // ── Game creation & joining ──

    @Transactional
    public Game createGame() {
        Game game = Game.builder()
                .status(GameStatus.WAITING)
                .boardSize(4)
                .startedAt(LocalDateTime.now())
                .build();
        return gameRepo.save(game);
    }

    @Transactional
    public Game joinGame(Long gameId, String alias) {
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found: " + gameId));

        Player player = getOrCreatePlayer(alias);

        if (game.getPlayer1() == null) {
            game.setPlayer1(player);
        } else if (game.getPlayer2() == null && !alias.equals(game.getPlayer1().getUsername())) {
            game.setPlayer2(player);
        }

        return gameRepo.save(game);
    }

    // ── Boat configuration + matchmaking ──

    @Transactional
    public void addPositionConfig(Long gameId, List<int[]> coordinates, String alias, String label) {
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found: " + gameId));

        // Validate: exactly 2 adjacent positions
        if (coordinates.size() != 2) {
            throw new IllegalArgumentException("Boat must have exactly 2 positions");
        }
        int[] pos1 = coordinates.get(0);
        int[] pos2 = coordinates.get(1);
        validateAdjacent(pos1, pos2);
        validateBounds(pos1, game.getBoardSize());
        validateBounds(pos2, game.getBoardSize());

        // Add to matchmaking queue (positions saved only when matched)
        waitingQueue.add(new WaitingPlayer(alias, gameId, coordinates));
        log.info("Player {} added to matchmaking queue (gameId={})", alias, gameId);

        // Try to match
        tryMatchmaking();
    }

    private void tryMatchmaking() {
        // Need at least 2 players in queue
        while (waitingQueue.size() >= 2) {
            WaitingPlayer p1 = waitingQueue.poll();
            WaitingPlayer p2 = waitingQueue.poll();

            if (p1 == null || p2 == null) break;

            // Ensure they are different players
            if (p1.alias.equals(p2.alias)) {
                waitingQueue.add(p1); // put back, skip
                break;
            }

            log.info("Matching {} vs {}", p1.alias, p2.alias);
            startMatchedGame(p1, p2);
        }
    }

    @Transactional
    public void startMatchedGame(WaitingPlayer wp1, WaitingPlayer wp2) {
        Player player1 = getOrCreatePlayer(wp1.alias);
        Player player2 = getOrCreatePlayer(wp2.alias);

        // Create the actual game
        Game game = Game.builder()
                .status(GameStatus.IN_PROGRESS)
                .player1(player1)
                .player2(player2)
                .boardSize(4)
                .currentTurn(wp1.alias) // first player starts
                .startedAt(LocalDateTime.now())
                .build();
        game = gameRepo.save(game);

        // Save boat positions for player 1
        for (int[] coord : wp1.positions) {
            positionRepo.save(new Position(game, coord[0], coord[1], wp1.alias, "boat"));
        }
        // Save boat positions for player 2
        for (int[] coord : wp2.positions) {
            positionRepo.save(new Position(game, coord[0], coord[1], wp2.alias, "boat"));
        }

        // Broadcast GAME_STARTED to both players
        Map<String, Object> startData = new LinkedHashMap<>();
        startData.put("id", game.getId());
        startData.put("status", "IN_PROGRESS");
        startData.put("player1", wp1.alias);
        startData.put("player2", wp2.alias);
        startData.put("currentTurn", wp1.alias);
        startData.put("boardSize", 4);

        Map<String, Object> startEvent = new LinkedHashMap<>();
        startEvent.put("type", "GAME_STARTED");
        startEvent.put("data", startData);

        messagingTemplate.convertAndSend("/topic/updates", startEvent);

        // Send each player their own boat positions privately
        sendPlayerBoatPositions(wp1.alias, wp1.positions, game.getId());
        sendPlayerBoatPositions(wp2.alias, wp2.positions, game.getId());

        log.info("Game {} started: {} vs {}", game.getId(), wp1.alias, wp2.alias);
    }

    private void sendPlayerBoatPositions(String alias, List<int[]> positions, Long gameId) {
        List<Map<String, Integer>> posList = new ArrayList<>();
        for (int[] p : positions) {
            posList.add(Map.of("row", p[0], "col", p[1]));
        }
        Map<String, Object> event = Map.of(
                "type", "BOAT_POSITIONS",
                "data", Map.of("gameId", gameId, "positions", posList)
        );
        messagingTemplate.convertAndSend("/topic/updates/" + alias, event);
    }

    // ── Process move (guess) ──

    @Transactional
    public MoveResultDto processMove(Long gameId, String alias, int row, int col) {
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found: " + gameId));

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Game is not in progress");
        }

        if (!alias.equals(game.getCurrentTurn())) {
            throw new IllegalStateException("Not your turn! Current turn: " + game.getCurrentTurn());
        }

        // Determine opponent
        String opponent = getOpponent(game, alias);

        // Check if this position is part of opponent's boat
        boolean isHit = game.hasPositionAt(row, col, opponent);
        String result = isHit ? "HIT" : "MISS";

        // Save the choice
        Player player = playerRepo.findByUsername(alias)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + alias));
        Choice choice = Choice.builder()
                .game(game)
                .player(player)
                .row(row)
                .col(col)
                .result(result)
                .build();
        choiceRepo.save(choice);

        // Check if player has found both cells of opponent's boat
        boolean gameWon = checkWin(game, alias, opponent);

        String nextTurn;
        if (gameWon) {
            game.setWinner(alias);
            game.finish();
            nextTurn = null;
        } else {
            // Switch turns
            nextTurn = opponent;
            game.setCurrentTurn(nextTurn);
        }
        gameRepo.save(game);

        MoveResultDto moveResult = new MoveResultDto(
                gameId, alias, row, col, null, result, 0,
                isHit ? "Ai nimerit barcuta!" : "Ai ratat!",
                nextTurn, game.getCurrentRound()
        );

        // Broadcast MOVE_MADE
        Map<String, Object> moveEvent = Map.of("type", "MOVE_MADE", "data", moveResult);
        messagingTemplate.convertAndSend("/topic/updates", moveEvent);

        // If game over, broadcast GAME_OVER
        if (gameWon) {
            Map<String, Object> overEvent = Map.of("type", "GAME_OVER", "data",
                    Map.of("gameId", gameId, "winner", alias));
            messagingTemplate.convertAndSend("/topic/updates", overEvent);
        }

        return moveResult;
    }

    private boolean checkWin(Game game, String guesser, String opponent) {
        // Get all opponent's boat positions
        List<Position> opponentBoat = game.getPositionsFor(opponent);

        // Get all hits by guesser on opponent's positions
        List<Choice> guesserChoices = choiceRepo.findByGameId(game.getId()).stream()
                .filter(c -> c.getPlayer() != null
                        && guesser.equals(c.getPlayer().getUsername())
                        && "HIT".equals(c.getResult()))
                .toList();

        // Check if every boat cell has been hit
        for (Position boatPos : opponentBoat) {
            boolean found = guesserChoices.stream()
                    .anyMatch(c -> c.getRow() == boatPos.getRow() && c.getCol().equals(boatPos.getCol()));
            if (!found) return false;
        }
        return !opponentBoat.isEmpty();
    }

    private String getOpponent(Game game, String alias) {
        String p1 = game.getPlayer1() != null ? game.getPlayer1().getUsername() : null;
        String p2 = game.getPlayer2() != null ? game.getPlayer2().getUsername() : null;
        if (alias.equals(p1)) return p2;
        if (alias.equals(p2)) return p1;
        throw new IllegalArgumentException("Player " + alias + " is not in this game");
    }

    // ── Stats (REST requirement 4) ──

    public List<StatsService.GameSummaryDto> getPlayerGames(String alias) {
        return statsService.getPlayerHistory(alias);
    }

    // ── Helpers ──

    private Player getOrCreatePlayer(String username) {
        return playerRepo.findByUsername(username).orElseGet(() -> {
            Player p = new Player();
            p.setUsername(username);
            return playerRepo.save(p);
        });
    }

    private void validateAdjacent(int[] pos1, int[] pos2) {
        int rowDiff = Math.abs(pos1[0] - pos2[0]);
        int colDiff = Math.abs(pos1[1] - pos2[1]);
        boolean adjacent = (rowDiff == 0 && colDiff == 1) || (rowDiff == 1 && colDiff == 0);
        if (!adjacent) {
            throw new IllegalArgumentException("Boat positions must be adjacent (same row or column)");
        }
    }

    private void validateBounds(int[] pos, int boardSize) {
        if (pos[0] < 0 || pos[0] >= boardSize || pos[1] < 0 || pos[1] >= boardSize) {
            throw new IllegalArgumentException("Position out of bounds: [" + pos[0] + "," + pos[1] + "]");
        }
    }

    // ── Inner classes ──

    private static class WaitingPlayer {
        final String alias;
        final Long originalGameId;
        final List<int[]> positions;

        WaitingPlayer(String alias, Long originalGameId, List<int[]> positions) {
            this.alias = alias;
            this.originalGameId = originalGameId;
            this.positions = positions;
        }
    }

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
}
