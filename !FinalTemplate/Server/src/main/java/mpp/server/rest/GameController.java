package mpp.server.rest;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.model.Round;
import mpp.server.service.MainService;
import mpp.server.service.RestServices;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api") // Changed root to generic API path
public class GameController {

    // Removed embedded IDs from request bodies where path variables are cleaner
    public record JoinRequestDto(String username, int age) {}
    public record ConfigSelectionDto(String selectedConfigValue) {}
    public record MoveSubmissionDto(Long playerId, String movePayload) {}
    public record ConfigAdditionDto(String categoryOrType, String contentValue, Integer points) {}

    public record PlayerDto(Long id, String username, int age) {}
    public record RoundHistoryDto(
            Long id,
            int roundNumber,
            String roundContextKey,
            String playerSubmission,
            int pointsEarned,
            PlayerDto player
    ) {}

    private final MainService mainService;
    private final RestServices restServices;

    public GameController(MainService mainService, RestServices restServices) {
        this.mainService = mainService;
        this.restServices = restServices;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 1. LOBBY ENTRY (HTTP POST) -> Target: Collection endpoint
    // ═════════════════════════════════════════════════════════════════════════
    @PostMapping("/games/lobby")
    public ResponseEntity<Game> joinLobby(@RequestBody JoinRequestDto request) {
        Game activeRoom = mainService.joinLobby(request.username(), request.age());
        return ResponseEntity.ok(activeRoom);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 2. CONFIGURATION PHASE CHOICE LOCK -> Target: Nested sub-resource
    // ═════════════════════════════════════════════════════════════════════════
    @PutMapping("/games/{gameId}/configuration")
    public ResponseEntity<Map<String, String>> chooseConfiguration(
            @PathVariable Long gameId,
            @RequestBody ConfigSelectionDto dto) {
        mainService.selectGameConfiguration(gameId, dto.selectedConfigValue());
        return ResponseEntity.ok(Map.of("message", "Configuration applied successfully."));
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 3. GAME MOVE SUBMISSION -> Target: Deeply nested sub-resource collection
    // ═════════════════════════════════════════════════════════════════════════
    @PostMapping("/games/{gameId}/rounds/{roundNum}/moves")
    public ResponseEntity<Map<String, String>> submitMove(
            @PathVariable Long gameId,
            @PathVariable int roundNum,
            @RequestBody MoveSubmissionDto dto) {
        mainService.submitPlayerMove(gameId, dto.playerId(), dto.movePayload(), roundNum);
        return ResponseEntity.ok(Map.of("message", "Move recorded successfully."));
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 4. SERVICE REST (1) - REQUIREMENT 5: HISTORY FILTER (HTTP GET)
    // ═════════════════════════════════════════════════════════════════════════
    @GetMapping("/games/{gameId}/history")
    public ResponseEntity<List<RoundHistoryDto>> getFilteredGameHistory(
            @PathVariable Long gameId,
            @RequestParam int totalRounds) {

        List<Round> historicalLog = restServices.getGameHistoryFiltered(gameId, totalRounds);

        List<RoundHistoryDto> dtoList = historicalLog.stream()
                .map(round -> new RoundHistoryDto(
                        round.getId(),
                        round.getRoundNumber(),
                        round.getRoundContextKey(),
                        round.getPlayerSubmission(),
                        round.getPointsEarned(),
                        round.getPlayer() != null ? new PlayerDto(
                                round.getPlayer().getId(),
                                round.getPlayer().getUsername(),
                                round.getPlayer().getAge()
                        ) : null
                ))
                .toList();

        return ResponseEntity.ok(dtoList);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 5. SERVICE REST (2) - REQUIREMENT 6: INDEPENDENT ADMIN ADDITIONS (HTTP POST)
    // ═════════════════════════════════════════════════════════════════════════
    @PostMapping("/configs") // Plural resource noun creation
    public ResponseEntity<?> addNewIndependentConfig(@RequestBody ConfigAdditionDto dto) {
        try {
            ConfigItem savedItem = restServices.addConfigItemIndependent(
                    dto.categoryOrType(),
                    dto.contentValue(),
                    dto.points()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(savedItem);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
// 📦 EXAM REUSABLE DATA TRANSFER OBJECTS (Keep in same file to save time)
// ═════════════════════════════════════════════════════════════════════════
