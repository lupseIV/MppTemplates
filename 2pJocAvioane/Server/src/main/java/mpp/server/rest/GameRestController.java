package mpp.server.rest;

import mpp.model.Choice;
import mpp.model.Game;
import mpp.repository.impl.GameHibernateRepo;
import mpp.repository.impl.PlayerHibernateRepo;
import mpp.server.exception.ResourceNotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoint: GET /api/games/player/{username}
 * Returns all games played by a specific user with participant IDs,
 * airplane positions and winner.
 *
 * Test with browser extension (e.g. Talend API Tester):
 *   GET http://localhost:8080/api/games/player/alice
 */
@RestController
@RequestMapping("/api/games")
public class GameRestController extends BaseRestController {

    private final GameHibernateRepo gameRepo;
    private final PlayerHibernateRepo playerRepo;

    public GameRestController(GameHibernateRepo gameRepo, PlayerHibernateRepo playerRepo) {
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }

    @GetMapping("/player/{username}")
    public ResponseEntity<?> getGamesByPlayer(@PathVariable String username) {
        var player = playerRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + username));

        List<Game> games = gameRepo.findByPlayer(player.getId());
        List<GameDto> dtos = games.stream().map(this::toDto).toList();
        return ok(dtos);
    }

    // ── DTO ─────────────────────────────────────────────────────────────────

    private GameDto toDto(Game game) {
        String p1PlanePos = findPlanePos(game, game.getPlayer1().getId());
        String p2PlanePos = game.getPlayer2() != null
                ? findPlanePos(game, game.getPlayer2().getId()) : null;

        return new GameDto(
                game.getId().toString(),
                game.getPlayer1().getId().toString(),
                game.getPlayer1().getUsername(),
                game.getPlayer2() != null ? game.getPlayer2().getId().toString() : null,
                game.getPlayer2() != null ? game.getPlayer2().getUsername() : null,
                p1PlanePos,
                p2PlanePos,
                game.getWinner() != null ? game.getWinner().getId().toString() : null,
                game.getWinner() != null ? game.getWinner().getUsername() : null,
                game.getStatus().toString()
        );
    }

    private String findPlanePos(Game game, UUID playerId) {
        return game.getBoard().stream()
                .filter(Choice::isPlane)
                .filter(c -> c.getPlayer() != null && c.getPlayer().getId().equals(playerId))
                .findFirst()
                .map(c -> c.getRowPosition() + "," + c.getColumnPosition())
                .orElse(null);
    }

    public record GameDto(
            String gameId,
            String player1Id,
            String player1Username,
            String player2Id,
            String player2Username,
            String player1PlanePosition,
            String player2PlanePosition,
            String winnerId,
            String winnerUsername,
            String status
    ) {}
}
