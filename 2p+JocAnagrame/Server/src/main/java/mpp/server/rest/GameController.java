package mpp.server.rest;

import mpp.model.Game;
import mpp.model.PlayerState;
import mpp.server.service.MainService;
import mpp.server.service.dto.PlayWordRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameController {

    private final MainService mainService;

    public GameController(MainService mainService) {
        this.mainService = mainService;
    }

    /**
     * GET /api/game/status
     */
    @GetMapping("/status")
    public ResponseEntity<?> getStatus() {
        return mainService.getCurrentSession()
                .map(session -> {
                    List<String> players = session.getActivePlayers().stream()
                            .map(PlayerState::getUsername)
                            .toList();

                    return ResponseEntity.ok(Map.of(
                            "status", session.getStatus().name(),
                            "activePlayers", players,
                            "winner", session.getWinner() != null ? session.getWinner() : ""
                    ));
                })
                .orElseGet(() -> ResponseEntity.ok(Map.of("status", "NOT_STARTED", "activePlayers", List.of())));
    }

    /**
     * POST /api/game/start
     */
    @PostMapping("/start")
    public ResponseEntity<?> startGame(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
        }

        mainService.registerUserActive(username);

        Game session = mainService.initializeGame(username);
        return ResponseEntity.ok(Map.of("message", "Game starting", "sessionId", session.getId()));
    }

    /**
     * POST /api/game/play-word
     * Trimite cuvantul ghicit de un jucator
     */
    @PostMapping("/play-word")
    public ResponseEntity<?> playWord(@RequestBody PlayWordRequest req) {
        mainService.playWord(req.username(), req.guessedWord());
        return ResponseEntity.ok(Map.of("message", "Cuvant inregistrat. Asteptare adversari..."));
    }

    /**
     * POST /api/game/reset
     */
    @PostMapping("/reset")
    public ResponseEntity<?> resetGame() {
        mainService.resetGame();
        return ResponseEntity.ok(Map.of("message", "Game reset successful"));
    }

    /**
     * GET /api/game/details
     * Cerinta 4: Serviciu REST pentru vizualizarea jocurilor jucate de un participant
     * (toti participantii la un joc, cuvintele alese de server, castigatorul fiecarui joc si punctele obtinute)
     */
    @GetMapping("/details")
    public ResponseEntity<?> getGameDetails() {
        List<Game> allGames = mainService.getAllGames();

        List<Map<String, Object>> gamesData = allGames.stream()
                .map(game -> {
                    Map<String, Object> gameInfo = new LinkedHashMap<>();
                    gameInfo.put("gameId", game.getId());
                    gameInfo.put("status", game.getStatus().name());
                    gameInfo.put("winner", game.getWinner() != null ? game.getWinner() : "");

                    // Participantii si punctele lor
                    List<Map<String, Object>> playersData = game.getActivePlayers().stream()
                            .map(ps -> {
                                Map<String, Object> playerInfo = new LinkedHashMap<>();
                                playerInfo.put("username", ps.getUsername());
                                playerInfo.put("totalScore", ps.getScore());
                                playerInfo.put("lettersReceived", ps.getInitialLetters());
                                return playerInfo;
                            })
                            .toList();
                    gameInfo.put("participants", playersData);

                    // Rundele jocului
                    List<Map<String, Object>> roundsData = game.getRounds().stream()
                            .map(r -> {
                                Map<String, Object> roundInfo = new LinkedHashMap<>();
                                roundInfo.put("roundNumber", r.getRoundNumber());
                                roundInfo.put("targetWord", r.getTargetWord());
                                roundInfo.put("playerGuesses", r.getPlayerChoices());
                                roundInfo.put("roundScores", r.getRoundScores());
                                return roundInfo;
                            })
                            .toList();
                    gameInfo.put("rounds", roundsData);

                    return gameInfo;
                })
                .toList();

        return ResponseEntity.ok(gamesData);
    }
}
