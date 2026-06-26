package mpp.server.rest;

import mpp.server.service.MainService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/configs")
public class ConfigRestController {

    private final MainService mainService;

    public ConfigRestController(MainService mainService) {
        this.mainService = mainService;
    }

    /**
     * REST 2 (Cerinta 6): Adaugarea unei noi configuratii.
     * Body: { "numPlayers": N, "values": [v1, v2, ..., v2N] }
     * Valideaza ca s-au introdus exact 2*N valori naturale nenule.
     */
    @PostMapping
    public ResponseEntity<?> addConfiguration(@RequestBody Map<String, Object> body) {
        try {
            Object npObj = body.get("numPlayers");
            if (npObj == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "numPlayers is required"));
            }
            int numPlayers = npObj instanceof Number ? ((Number) npObj).intValue() : Integer.parseInt(String.valueOf(npObj));

            @SuppressWarnings("unchecked")
            List<Object> rawValues = (List<Object>) body.get("values");
            if (rawValues == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "values is required"));
            }

            List<Integer> values = rawValues.stream()
                    .map(v -> v instanceof Number ? ((Number) v).intValue() : Integer.parseInt(String.valueOf(v)))
                    .toList();

            Map<String, Object> result = mainService.addConfiguration(numPlayers, values);
            return ResponseEntity.ok(result);

        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
