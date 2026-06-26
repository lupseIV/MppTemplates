package mpp.server.rest;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.server.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/games")
public class GameRestController extends BaseRestController {

    private final GameService gameService;

    public GameRestController(GameService gameService) {
        this.gameService = gameService;
    }

    public record GameDto(
            String gameId,
            String player1Id, String player1Username,
            String player2Id, String player2Username,
            String player1PlanePosition,
            String player2PlanePosition,
            String winnerId, String winnerUsername,
            String state
    ) {}

    @GetMapping("/player/{username}")
    public ResponseEntity<List<GameDto>> getGamesByPlayer(@PathVariable String username) {
        List<GameDto> dtos = gameService.getGamesByPlayer(username).stream()
                .map(this::toDto)
                .toList();
        return ok(dtos);
    }

    private GameDto toDto(Game g) {
        String p1Plane = findPlane(g, g.getPlayer1() != null ? g.getPlayer1().getId().toString() : null);
        String p2Plane = findPlane(g, g.getPlayer2() != null ? g.getPlayer2().getId().toString() : null);
        return new GameDto(
                g.getId().toString(),
                g.getPlayer1() != null ? g.getPlayer1().getId().toString() : null,
                g.getPlayer1() != null ? g.getPlayer1().getUsername() : null,
                g.getPlayer2() != null ? g.getPlayer2().getId().toString() : null,
                g.getPlayer2() != null ? g.getPlayer2().getUsername() : null,
                p1Plane, p2Plane,
                g.getWinner() != null ? g.getWinner().getId().toString() : null,
                g.getWinner() != null ? g.getWinner().getUsername() : null,
                g.getState() != null ? g.getState().name() : null
        );
    }

    private String findPlane(Game g, String ownerIdStr) {
        if (ownerIdStr == null) return null;
        return g.getChoices().stream()
                .filter(c -> c.isPlane()
                        && c.getPlaneOwner() != null
                        && c.getPlaneOwner().getId().toString().equals(ownerIdStr))
                .findFirst()
                .map(c -> c.getRow() + "," + c.getCol())
                .orElse(null);
    }
}
