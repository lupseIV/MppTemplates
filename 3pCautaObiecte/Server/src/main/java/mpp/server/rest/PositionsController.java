package mpp.server.rest;

import mpp.model.Player;
import mpp.model.PlayerConfig;
import mpp.server.service.MainService;
import mpp.server.service.dto.GameDto;
import mpp.server.service.dto.NewConfigDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;

@RestController
@RequestMapping("/api/positions")
public class PositionsController {

    private final MainService mainService;

    public PositionsController(MainService mainService) {
        this.mainService = mainService;
    }

    @PostMapping
    public ResponseEntity<GameDto> create(@RequestBody NewConfigDto newConfigDto) {
        Player player = mainService.findPlayerByUsername(newConfigDto.username())
                .orElseThrow(() -> new RuntimeException("Player not found: " + newConfigDto.username()));

        PlayerConfig config = new PlayerConfig();
        config.setPlayer(player);
        config.setPositions(new HashSet<>(newConfigDto.positions()));

        GameDto gameDto = mainService.createPlayerConfig(config);
        return ResponseEntity.status(HttpStatus.CREATED).body(gameDto);
    }
}
