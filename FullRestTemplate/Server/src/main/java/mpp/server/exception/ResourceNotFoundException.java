package mpp.server.exception;

/**
 * Throw this when a requested resource doesn't exist in the DB.
 * GlobalExceptionHandler maps this to HTTP 404 with a ProblemDetail body.
 *
 * Usage:
 *   throw new ResourceNotFoundException("Game with id " + id + " not found");
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
