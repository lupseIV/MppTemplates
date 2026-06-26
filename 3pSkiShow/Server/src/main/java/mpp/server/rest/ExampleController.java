package mpp.server.rest;

import mpp.model.Participant;
import mpp.server.exception.ResourceNotFoundException;
import mpp.server.service.MainService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ══════════════════════════════════════════════════════════════════
 * BOILERPLATE CONTROLLER — copy, rename, adapt for your exam.
 * Shows how to do CRUD + broadcast updates via EventService.
 * ══════════════════════════════════════════════════════════════════
 *
 * Pattern:
 *   1. REST endpoint handles the request (GET/POST/PUT/DELETE)
 *   2. On mutations (POST/PUT/DELETE), broadcast an Event via EventService
 *   3. All connected Angular clients receive the event on /topic/updates
 *   4. Angular updates its local list via the effect() pattern
 *
 * Replace:
 *   - "items" with your entity name (e.g. "participants", "rides")
 *   - Inject your actual repository instead of the placeholder comments
 *   - Replace the DTO records with your actual DTOs
 */
@RestController
@RequestMapping("/api/participants")
public class ExampleController {

    private final MainService service;

    public ExampleController(MainService eventService) {
        this.service = eventService;
    }

    // ── GET all ─────────────────────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<List<MainService.ParticipantDto>> getAll(
            @RequestParam(required = false) String status
    ) {
        List<MainService.ParticipantDto> participants = new ArrayList<>();
        if( status != null ) {
            participants.addAll(service.findAllByStatus(status));
        } else {
            participants.addAll(service.findAll());
        }

         return ResponseEntity.ok(participants);
    }

    // ── POST — add grade for participant ───────────────────────────────────

    @PostMapping("/{id}/grade")
    public ResponseEntity<?> addGrade(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        try {
            String juryUsername = authentication.getName();
            int grade = ((Number) body.get("grade")).intValue();
            service.newGrade(id, juryUsername, grade);
            return ResponseEntity.ok(Map.of("message", "Grade added successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
