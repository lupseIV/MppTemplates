package mpp.server.rest;

import mpp.server.exception.ResourceNotFoundException;
import org.springframework.http.ResponseEntity;

/**
 * Base class for REST controllers. Provides convenience methods for common responses.
 * Throwing helpers delegate to GlobalExceptionHandler via the exception types it handles.
 *
 * Usage:
 *   @RestController
 *   @RequestMapping("/api/games")
 *   public class ParticipantController extends BaseRestController {
 *
 *       @GetMapping("/{id}")
 *       public ResponseEntity<?> getGame(@PathVariable Long id) {
 *           return gameService.findById(id)
 *               .map(this::ok)
 *               .orElseThrow(() -> new ResourceNotFoundException("Game " + id + " not found"));
 *       }
 *   }
 */
public abstract class BaseRestController {

    protected <T> ResponseEntity<T> ok(T body) {
        return ResponseEntity.ok(body);
    }

    protected <T> ResponseEntity<T> created(T body) {
        return ResponseEntity.status(201).body(body);
    }

    /** Throws ResourceNotFoundException → GlobalExceptionHandler returns 404 ProblemDetail */
    protected <T> ResponseEntity<T> notFound(String message) {
        throw new ResourceNotFoundException(message);
    }

    /** Throws IllegalArgumentException → GlobalExceptionHandler returns 400 ProblemDetail */
    protected <T> ResponseEntity<T> badRequest(String message) {
        throw new IllegalArgumentException(message);
    }

    /** Throws IllegalStateException → GlobalExceptionHandler returns 409 ProblemDetail */
    protected <T> ResponseEntity<T> conflict(String message) {
        throw new IllegalStateException(message);
    }
}
