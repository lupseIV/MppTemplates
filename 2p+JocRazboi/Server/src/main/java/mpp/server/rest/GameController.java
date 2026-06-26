package mpp.server.rest;

import mpp.model.Game;
import mpp.model.PlayerState;
import mpp.server.service.MainService;
import mpp.server.service.dto.PlayCardRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
     * Folosit la initializare (ngOnInit) și la Refresh (F5) pentru a verifica
     * dacă un utilizator sosit târziu trebuie trimis în starea de 'waiting'.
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
     * Apelat de oricare dintre utilizatorii autentificați pentru a porni jocul.
     */
    @PostMapping("/start")
    public ResponseEntity<?> startGame(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        if (username == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username is required"));
        }

        // Înregistrăm utilizatorul ca activ înainte de a genera meciul
        mainService.registerUserActive(username);

        Game session = mainService.initializeGame(username);
        return ResponseEntity.ok(Map.of("message", "Game starting", "sessionId", session.getId()));
    }

    /**
     * POST /api/game/reset
     */
    @PostMapping("/reset")
    public ResponseEntity<?> resetGame() {
        mainService.resetGame();
        return ResponseEntity.ok(Map.of("message", "Game reset successful"));
    }

    @PostMapping("/play-card")
    public ResponseEntity<?> playCard(@RequestBody PlayCardRequest req) {
        mainService.playCard(req.username(), req.card());
        return ResponseEntity.ok(Map.of("message", "Carte înregistrată. Așteptare adversari..."));
    }

    /**
     * GET /api/game/details
     * Cerința 4: Serviciu REST pentru vizualizarea datelor unui joc
     * (participanții, cărțile primite, câștigătorul, cărțile câștigate)
     */
    @GetMapping("/details")
    public ResponseEntity<?> getGameDetails() {
        return mainService.getCurrentSession()
                .map(session -> {
                    List<Map<String, Object>> playersData = session.getActivePlayers().stream()
                            .map(ps -> {
                                Map<String, Object> playerInfo = new java.util.LinkedHashMap<>();
                                playerInfo.put("username", ps.getUsername());
                                playerInfo.put("cardsReceivedFromServer", ps.getInitialCards());
                                playerInfo.put("remainingCards", ps.getCards());
                                playerInfo.put("cardsWon", ps.getScore());
                                return playerInfo;
                            })
                            .toList();

                    List<Map<String, Object>> roundsData = session.getRounds().stream()
                            .map(r -> {
                                Map<String, Object> roundInfo = new java.util.LinkedHashMap<>();
                                roundInfo.put("roundNumber", r.getRoundNumber());
                                roundInfo.put("playerChoices", r.getPlayerChoices());
                                roundInfo.put("roundWinner", r.getRoundWinner());
                                roundInfo.put("wonCards", r.getWonCards());
                                return roundInfo;
                            })
                            .toList();

                    Map<String, Object> result = new java.util.LinkedHashMap<>();
                    result.put("gameId", session.getId());
                    result.put("status", session.getStatus().name());
                    result.put("participants", playersData);
                    result.put("rounds", roundsData);
                    result.put("winner", session.getWinner() != null ? session.getWinner() : "");

                    return ResponseEntity.ok(result);
                })
                .orElseGet(() -> ResponseEntity.ok(Map.of("status", "NO_GAME", "participants", List.of())));
    }
}
