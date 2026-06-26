package mpp.server.rest;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.model.Player;
import mpp.server.service.MainService;
import mpp.server.service.dto.PlayerStats;
import org.apache.coyote.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameController {

    private static final Logger log = LoggerFactory.getLogger(GameController.class);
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
                    List<String> players = session.getPlayers().stream()
                            .map(Player::getUsername)
                            .toList();
                    log.info("Game status: {}, active players: {}", session.getStatus(), players);
                    return ResponseEntity.ok(Map.of(
                            "status", session.getStatus().name(),
                            "activePlayers", players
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

    @PostMapping("/words")
    public ResponseEntity<?> startWord(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
        }

        String  word = body.get("word");
        if (word == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Word is required"));
        }

        mainService.registerWordForUser(username, word);
        return ResponseEntity.ok(Map.of("message", "Word received"));
    }

    @PutMapping("/guess")
    public ResponseEntity<?> guess(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
        }

        String guessFor = body.get("guessingFor");
        if (guessFor == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Guessing for is required"));
        }

        String letter = body.get("letterGuess");
        if (letter == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "LetterGuess is required"));
        }

         mainService.registerGuess(username, guessFor, letter);
        return ResponseEntity.ok(Map.of("message", "Guess registered"));
    }

    @GetMapping("/{gameId}/{playerId}/choices")
    public ResponseEntity<PlayerStats> getChoicesFor(@PathVariable Long gameId, @PathVariable Long playerId) throws BadRequestException {
        PlayerStats stats = mainService.getPlayerStatsForGame(gameId, playerId);
        return ResponseEntity.ok(stats);
    }
}
