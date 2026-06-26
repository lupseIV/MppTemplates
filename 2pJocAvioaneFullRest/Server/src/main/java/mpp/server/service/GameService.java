package mpp.server.service;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.GameState;
import mpp.repository.impl.GameHibernateRepo;
import mpp.repository.impl.PlayerHibernateRepo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class GameService extends BaseService {

    private final PlayerHibernateRepo playerRepo;
    private final GameHibernateRepo gameRepo;
    private final PasswordEncoder passwordEncoder;

    private record WaitingEntry(String username, int row, int col) {}
    private final AtomicReference<WaitingEntry> waitingEntry = new AtomicReference<>();

    private final Map<String, String> opponents      = new ConcurrentHashMap<>();
    private final Map<String, int[]>  planePositions = new ConcurrentHashMap<>();
    private final Map<String, String> currentTurns   = new ConcurrentHashMap<>();
    private final Map<String, UUID>   activeGameIds  = new ConcurrentHashMap<>();
    private final Map<String, String> sessionToUser  = new ConcurrentHashMap<>();

    public GameService(SimpMessagingTemplate messaging,
                       PlayerHibernateRepo playerRepo,
                       GameHibernateRepo gameRepo,
                       PasswordEncoder passwordEncoder) {
        super(messaging);
        this.playerRepo      = playerRepo;
        this.gameRepo        = gameRepo;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean authenticate(String username, String password) {
        return playerRepo.findByUsername(username)
                .map(p -> passwordEncoder.matches(password, p.getPassword()))
                .orElse(false);
    }

    public synchronized void trySetPositionAndMatch(String username, int row, int col) {
        planePositions.put(username, new int[]{row, col});
        WaitingEntry waiting = waitingEntry.getAndSet(null);
        if (waiting != null && !waiting.username().equals(username)) {
            createGame(waiting.username(), username);
        } else {
            waitingEntry.set(new WaitingEntry(username, row, col));
            sendToUser(username, "notify", Map.of("type", "WAITING", "msg", "Waiting for opponent..."));
        }
    }

    private void createGame(String p1, String p2) {
        opponents.put(p1, p2);
        opponents.put(p2, p1);
        currentTurns.put(p1, p1);
        currentTurns.put(p2, p1);

        var player1 = playerRepo.findByUsername(p1).orElseThrow();
        var player2 = playerRepo.findByUsername(p2).orElseThrow();

        int[] pos1 = planePositions.get(p1);
        int[] pos2 = planePositions.get(p2);

        Choice c1 = new Choice();
        c1.setPlayer(player1); c1.setPlane(true); c1.setPlaneOwner(player1);
        c1.setRow(pos1[0]); c1.setCol(pos1[1]);

        Choice c2 = new Choice();
        c2.setPlayer(player2); c2.setPlane(true); c2.setPlaneOwner(player2);
        c2.setRow(pos2[0]); c2.setCol(pos2[1]);

        Game game = new Game();
        game.setPlayer1(player1);
        game.setPlayer2(player2);
        game.setState(GameState.STARTED);
        game.setChoices(new ArrayList<>(List.of(c1, c2)));
        game = gameRepo.save(game);

        activeGameIds.put(p1, game.getId());
        activeGameIds.put(p2, game.getId());

        sendToUser(p1, "game-start", Map.of(
                "type", "GAME_START", "opponent", p2,
                "myPlane", pos1[0] + "," + pos1[1], "firstTurn", p1));
        sendToUser(p2, "game-start", Map.of(
                "type", "GAME_START", "opponent", p1,
                "myPlane", pos2[0] + "," + pos2[1], "firstTurn", p1));
    }

    public void processGuess(String guesser, int row, int col) {
        if (!guesser.equals(currentTurns.get(guesser))) {
            sendToUser(guesser, "error", Map.of("msg", "Not your turn!"));
            return;
        }
        String opponent = opponents.get(guesser);
        int[] plane = planePositions.get(opponent);
        boolean hit = plane[0] == row && plane[1] == col;

        String nextTurn;
        if (hit) {
            nextTurn = "";
        } else {
            currentTurns.put(guesser, opponent);
            currentTurns.put(opponent, opponent);
            nextTurn = opponent;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("type", "GUESS_RESULT");
        result.put("guesser", guesser);
        result.put("row", row);
        result.put("col", col);
        result.put("hit", hit);
        result.put("nextTurn", nextTurn);

        sendToUser(guesser, "guess-result", result);
        sendToUser(opponent, "guess-result", result);

        if (hit) finalizeGame(guesser, opponent);
    }

    private void finalizeGame(String winner, String loser) {
        UUID gameId = activeGameIds.get(winner);
        if (gameId != null) {
            gameRepo.findById(gameId).ifPresent(game -> {
                var winnerPlayer = playerRepo.findByUsername(winner).orElseThrow();
                game.setWinner(winnerPlayer);
                game.setState(GameState.FINISHED);
                gameRepo.update(game);
            });
        }
        Map<String, Object> end = Map.of("type", "GAME_END", "winner", winner);
        sendToUser(winner, "game-end", end);
        sendToUser(loser,  "game-end", end);

        opponents.remove(winner);      opponents.remove(loser);
        currentTurns.remove(winner);   currentTurns.remove(loser);
        activeGameIds.remove(winner);  activeGameIds.remove(loser);
        planePositions.remove(winner); planePositions.remove(loser);
    }

    public List<Game> getGamesByPlayer(String username) {
        return playerRepo.findByUsername(username)
                .map(p -> gameRepo.findByPlayer(p.getId()))
                .orElse(List.of());
    }

    public void onPlayerConnected(String username, String sessionId) {
        if (username != null) sessionToUser.put(sessionId, username);
    }

    public void onPlayerDisconnected(String sessionId) {
        String username = sessionToUser.remove(sessionId);
        if (username != null) {
            WaitingEntry w = waitingEntry.get();
            if (w != null && w.username().equals(username))
                waitingEntry.compareAndSet(w, null);
        }
    }
}
