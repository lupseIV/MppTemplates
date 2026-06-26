package mpp.server.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

/**
 * Global REST exception handler using Spring's built-in RFC 7807 Problem Details.
 * Requires spring.mvc.problemdetails.enabled=true in application.properties.
 *
 * All REST exceptions are caught here and returned as structured JSON:
 * {
 *   "type":     "about:blank",
 *   "title":    "Not Found",
 *   "status":   404,
 *   "detail":   "Game with id 5 not found",
 *   "instance": "/api/games/5"
 * }
 *
 * To add a new exception type, add a method annotated with @ExceptionHandler(YourException.class)
 * following the same pattern as below.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 404 — throw ResourceNotFoundException when an entity is not found in the DB */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleEntityNotFound(ResourceNotFoundException ex) {
        log.warn("Entity not found: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource Not Found");
        problem.setType(URI.create("about:blank"));
        return problem;
    }

    /** 400 — throw this for bad input / business rule violations */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Bad request: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Bad Request");
        problem.setType(URI.create("about:blank"));
        return problem;
    }

    /** 409 — throw this for state conflicts (e.g. game already started, user already logged in) */
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail handleIllegalState(IllegalStateException ex) {
        log.warn("Conflict: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflict");
        problem.setType(URI.create("about:blank"));
        return problem;
    }

    /** 500 — catch-all for anything unhandled */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneric(Exception ex) {
        log.error("Unhandled exception", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        problem.setTitle("Internal Server Error");
        problem.setType(URI.create("about:blank"));
        return problem;
    }
}
