package mpp.server.rest;

import mpp.server.exception.ResourceNotFoundException;
import mpp.server.service.EventService;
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
@RequestMapping("/api/items")
public class ExampleController {

    // TODO: inject your repository
    // private final ItemRepo itemRepo;
    private final EventService eventService;

    public ExampleController(EventService eventService /*, ItemRepo itemRepo */) {
        this.eventService = eventService;
        // this.itemRepo = itemRepo;
    }

    // ── GET all ─────────────────────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAll() {
        // TODO: return ResponseEntity.ok(itemRepo.findAll().stream().map(ItemDto::fromEntity).toList());
        return ResponseEntity.ok(List.of());
    }

    // ── GET by id ───────────────────────────────────────────────────────────

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        // TODO:
        // Item item = itemRepo.findById(id)
        //     .orElseThrow(() -> new ResourceNotFoundException("Item " + id + " not found"));
        // return ResponseEntity.ok(ItemDto.fromEntity(item));
        throw new ResourceNotFoundException("Item " + id + " not found");
    }

    // ── POST — create + broadcast CREATED ───────────────────────────────────

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        // TODO:
        // Item item = new Item();
        // item.setName((String) body.get("name"));
        // itemRepo.save(item);
        // ItemDto dto = ItemDto.fromEntity(item);

        // Broadcast to all connected clients
        // eventService.broadcast(new Event<>(EventType.CREATED, dto));
        // return ResponseEntity.status(HttpStatus.CREATED).body(dto);

        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    // ── PUT — update + broadcast UPDATED ────────────────────────────────────

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        // TODO:
        // Item item = itemRepo.findById(id)
        //     .orElseThrow(() -> new ResourceNotFoundException("Item " + id + " not found"));
        // item.setName((String) body.get("name"));
        // itemRepo.update(item);
        // ItemDto dto = ItemDto.fromEntity(item);

        // Broadcast to all connected clients
        // eventService.broadcast(new Event<>(EventType.UPDATED, dto));
        // return ResponseEntity.ok(dto);

        return ResponseEntity.ok(body);
    }

    // ── DELETE — delete + broadcast DELETED ──────────────────────────────────

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        // TODO:
        // Item item = itemRepo.findById(id)
        //     .orElseThrow(() -> new ResourceNotFoundException("Item " + id + " not found"));
        // itemRepo.delete(id);

        // Broadcast with id only (no data payload needed for deletes)
        // eventService.broadcast(new Event<>(EventType.DELETED, id.toString(), null));
        // return ResponseEntity.noContent().build();

        return ResponseEntity.noContent().build();
    }
}
