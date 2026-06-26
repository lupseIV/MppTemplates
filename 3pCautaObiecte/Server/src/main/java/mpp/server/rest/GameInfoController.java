package mpp.server.rest;

import mpp.server.service.MainService;
import mpp.server.service.dto.GamePlayersDto;
import mpp.server.service.dto.PlayerGuessesDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints 3 & 4 from the exam subject.
 */
@RestController
@RequestMapping("/api/games")
public class GameInfoController {

    private final MainService mainService;

    public GameInfoController(MainService mainService) {
        this.mainService = mainService;
    }

    /**
     * 3. View players in a game + their 3 initial object positions.
     */
    @GetMapping("/{gameId}/players")
    public ResponseEntity<GamePlayersDto> getGamePlayers(@PathVariable Long gameId) {
        return ResponseEntity.ok(mainService.getGamePlayers(gameId));
    }

    /**
     * 4. View a player's 3 guesses in a game + points per round.
     */
    @GetMapping("/{gameId}/players/{username}/guesses")
    public ResponseEntity<PlayerGuessesDto> getPlayerGuesses(
            @PathVariable Long gameId,
            @PathVariable String username) {
        return ResponseEntity.ok(mainService.getPlayerGuesses(gameId, username));
    }
}
