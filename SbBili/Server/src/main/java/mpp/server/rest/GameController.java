package mpp.server.rest;

import mpp.model.Game;
import mpp.server.service.MainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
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

    @PostMapping("/create")
    public ResponseEntity<?> createGame(Principal principal) {
        String alias = principal.getName();
        log.info("Create game request from: {}", alias);
        Game game = mainService.createGame();
        return ResponseEntity.ok(Map.of(
                "id", game.getId(),
                "status", game.getStatus().name(),
                "boardSize", game.getBoardSize(),
                "totalRounds", game.getTotalRounds()
        ));
    }

    @PostMapping("/{gameId}/join")
    public ResponseEntity<?> joinGame(@PathVariable Long gameId,
                                      @RequestBody Map<String, String> body,
                                      Principal principal) {
        String alias = body.getOrDefault("alias", principal.getName());
        log.info("Join game request: gameId={}, alias={}", gameId, alias);
        Game game = mainService.joinGame(gameId, alias);
        return ResponseEntity.ok(Map.of(
                "id", game.getId(),
                "status", game.getStatus().name(),
                "boardSize", game.getBoardSize(),
                "totalRounds", game.getTotalRounds(),
                "currentRound", game.getCurrentRound(),
                "currentTurn", game.getCurrentTurn() != null ? game.getCurrentTurn() : "",
                "playersJoined", game.getPlayers().size()
        ));
    }

    @PostMapping("/{gameId}/config/select")
    public ResponseEntity<?> selectConfig(@PathVariable Long gameId,
                                          @RequestBody Map<String, Object> body,
                                          Principal principal) {
        String alias = principal.getName();
        int configIndex = (Integer) body.get("configIndex");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> selectedConfig = (List<Map<String, Object>>) body.get("config");

        log.info("Config select: gameId={}, alias={}, index={}", gameId, alias, configIndex);
        Game game = mainService.selectConfig(gameId, alias, configIndex, selectedConfig);
        return ResponseEntity.ok(Map.of(
                "id", game.getId(),
                "status", game.getStatus().name(),
                "currentTurn", game.getCurrentTurn()
        ));
    }

    @PostMapping("/{gameId}/move")
    public ResponseEntity<?> processMove(@PathVariable Long gameId,
                                         @RequestBody Map<String, Object> body,
                                         Principal principal) {
        String alias = body.containsKey("alias") ? (String) body.get("alias") : principal.getName();
        Integer row = body.containsKey("row") && body.get("row") != null
                ? ((Number) body.get("row")).intValue() : null;
        Integer col = body.containsKey("col") && body.get("col") != null
                ? ((Number) body.get("col")).intValue() : null;
        String value = body.containsKey("value") ? (String) body.get("value") : null;

        log.info("Move request: gameId={}, alias={}", gameId, alias);
        MainService.MoveResultDto result = mainService.processMove(gameId, alias, row, col, value);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/waiting")
    public ResponseEntity<?> getWaitingGames() {
        List<Game> games = mainService.getWaitingGames();
        List<Map<String, Object>> result = games.stream()
                .map(g -> Map.<String, Object>of(
                        "gameId", g.getId(),
                        "playersJoined", g.getPlayers().size(),
                        "status", g.getStatus().name()
                )).toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{gameId}")
    public ResponseEntity<?> getGame(@PathVariable Long gameId) {
        Game game = mainService.getGame(gameId);
        return ResponseEntity.ok(Map.of(
                "id", game.getId(),
                "status", game.getStatus().name(),
                "boardSize", game.getBoardSize(),
                "totalRounds", game.getTotalRounds(),
                "currentRound", game.getCurrentRound(),
                "currentTurn", game.getCurrentTurn() != null ? game.getCurrentTurn() : "",
                "playersJoined", game.getPlayers().size()
        ));
    }
}
