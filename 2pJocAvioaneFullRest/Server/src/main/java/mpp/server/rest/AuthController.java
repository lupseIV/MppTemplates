package mpp.server.rest;

import mpp.server.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController extends BaseRestController {

    private final GameService gameService;

    public AuthController(GameService gameService) {
        this.gameService = gameService;
    }

    public record LoginRequest(String username, String password) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        boolean ok = gameService.authenticate(req.username(), req.password());
        if (!ok) return badRequest("Invalid username or password");
        return ok(Map.of("username", req.username(), "success", true));
    }
}
