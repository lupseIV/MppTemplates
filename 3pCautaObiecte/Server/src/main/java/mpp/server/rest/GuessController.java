package mpp.server.rest;

import mpp.server.service.MainService;
import mpp.server.service.dto.GuessRequestDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/guesses")
public class GuessController {

    private final MainService mainService;

    public GuessController(MainService mainService) {
        this.mainService = mainService;
    }

    @PostMapping
    public ResponseEntity<Void> submitGuess(@RequestBody GuessRequestDto dto) {
        mainService.submitGuess(dto);
        return ResponseEntity.ok().build();
    }
}
