package mpp.server.rest;

import mpp.server.service.MainService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final MainService mainService;

    public StatsController(MainService mainService) {
        this.mainService = mainService;
    }

    /**
     * REST 1 (Cerinta 5): jocurile unui jucator cu cel putin 5 puncte.
     * Pentru fiecare joc: numar runde, pozitia din fiecare runda, punctajul din runda.
     */
    @GetMapping("/players/{alias}/games")
    public ResponseEntity<?> getPlayerGames(@PathVariable String alias,
                                            @RequestParam(defaultValue = "5") int minPoints) {
        List<Map<String, Object>> games = mainService.getPlayerGamesWithMinPoints(alias, minPoints);
        return ResponseEntity.ok(games);
    }
}
