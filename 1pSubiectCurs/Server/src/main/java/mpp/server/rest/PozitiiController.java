package mpp.server.rest;

import mpp.server.service.PozitiiService;
import mpp.server.service.StatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class PozitiiController {

    private final PozitiiService service;

    public PozitiiController(PozitiiService service) {
        this.service = service;
    }

    // ── Game lifecycle ──────────────────────────────────────────────────

    @PostMapping("/start")
    public PozitiiService.StartResponse start(@RequestBody Map<String, String> body) {
        return service.startGame(body.get("alias"));
    }

    @PostMapping("/{id}/generate")
    public PozitiiService.GenerateResponse generate(@PathVariable Long id,
                                                     @RequestBody Map<String, String> body) {
        return service.generate(id, body.get("alias"));
    }

    // ── Leaderboard ─────────────────────────────────────────────────────

    @GetMapping("/leaderboard")
    public List<PozitiiService.LeaderboardEntry> leaderboard() {
        return service.getLeaderboard();
    }

    // ── REST 1: player game history ─────────────────────────────────────

    @GetMapping("/stats/{alias}")
    public List<StatsService.GameSummaryDto> playerGames(@PathVariable String alias) {
        return service.getPlayerGames(alias);
    }

    // ── REST 2: add config template ─────────────────────────────────────

    @PostMapping("/config")
    public ResponseEntity<Void> addConfig(@RequestBody Map<String, List<Integer>> body) {
        service.addConfigTemplate(body.get("values"));
        return ResponseEntity.ok().build();
    }

    // ── WebSocket connect/disconnect ────────────────────────────────────

    @MessageMapping("/register")
    public void register(SimpMessageHeaderAccessor header, Map<String, String> body) {
        service.registerSession(header.getSessionId(), body.get("alias"));
    }

    // Called automatically by WebSocketEventListener on disconnect
    public void onDisconnect(String sessionId) {
        service.removeSession(sessionId);
    }
}
