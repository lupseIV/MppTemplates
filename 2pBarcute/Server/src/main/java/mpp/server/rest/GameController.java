package mpp.server.rest;

import mpp.model.Game;
import mpp.server.service.MainService;
import mpp.server.service.StatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
@CrossOrigin(origins = "*")
public class GameController {

    private final MainService mainService;

    public GameController(MainService mainService) {
        this.mainService = mainService;
    }

    /**
     * Create a new game lobby.
     */
    @PostMapping("/create")
    public ResponseEntity<Game> createGame() {
        return ResponseEntity.ok(mainService.createGame());
    }

    /**
     * Join an existing game lobby.
     */
    @PostMapping("/{gameId}/join")
    public ResponseEntity<Game> joinGame(@PathVariable Long gameId, @RequestBody Map<String, String> body) {
        String alias = body.get("alias");
        return ResponseEntity.ok(mainService.joinGame(gameId, alias));
    }

    /**
     * Submit boat configuration (2 adjacent positions) + trigger matchmaking.
     * Body: { "coords": [[r1,c1],[r2,c2]], "owner": "alias", "label": null }
     */
    @PostMapping("/{gameId}/config/positions")
    public ResponseEntity<?> submitConfig(@PathVariable Long gameId, @RequestBody Map<String, Object> body) {
        String owner = (String) body.get("owner");
        @SuppressWarnings("unchecked")
        List<List<Integer>> coordsList = (List<List<Integer>>) body.get("coords");

        List<int[]> coordinates = coordsList.stream()
                .map(c -> new int[]{c.get(0), c.get(1)})
                .toList();

        mainService.addPositionConfig(gameId, coordinates, owner, "boat");
        return ResponseEntity.ok(Map.of("message", "Configuration submitted"));
    }

    /**
     * Process a move (guess a position on opponent's board).
     * Body: { "alias": "player", "row": 1, "col": 2 }
     */
    @PostMapping("/{gameId}/move")
    public ResponseEntity<MainService.MoveResultDto> processMove(
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> body) {

        String alias = (String) body.get("alias");
        int row = ((Number) body.get("row")).intValue();
        int col = ((Number) body.get("col")).intValue();

        MainService.MoveResultDto result = mainService.processMove(gameId, alias, row, col);
        return ResponseEntity.ok(result);
    }

    /**
     * Requirement 4: REST service — view all finished games of a user.
     * Returns participant IDs, boat positions, attempts per player, winner.
     */
    @GetMapping("/stats/{alias}")
    public ResponseEntity<List<StatsService.GameSummaryDto>> getPlayerHistory(@PathVariable String alias) {
        List<StatsService.GameSummaryDto> history = mainService.getPlayerGames(alias);
        return ResponseEntity.ok(history);
    }
}
