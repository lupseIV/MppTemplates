package mpp.server.rest;

import com.sun.tools.javac.Main;
import mpp.server.exception.ResourceNotFoundException;
import mpp.server.service.EventService;
import mpp.server.service.MainService;
import mpp.server.service.dto.Event;
import mpp.server.service.dto.EventType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
@RequestMapping("/api/game")
public class ExampleController {

    // TODO: inject your repository
    // private final ItemRepo itemRepo;
    private final MainService mainService;

    public ExampleController(MainService mainService) {
        this.mainService = mainService;
    }

    // ── GET all ─────────────────────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<?> getStatus(){
        return ResponseEntity.ok(Map.of("status", mainService.getStatus()));
    }
}
