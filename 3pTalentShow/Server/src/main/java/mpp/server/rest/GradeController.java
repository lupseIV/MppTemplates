package mpp.server.rest;

import mpp.server.service.MainService;
import mpp.server.service.dto.GradeDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/grades")
public class GradeController extends BaseRestController {

    private final MainService service;

    public GradeController(MainService service) {
        this.service = service;
    }

    /**
     * REST 1: View results entered by a specific jury member.
     * Only shows participants graded by this member.
     * GET /api/grades/jury/{juryMemberId}
     */
    @GetMapping("/jury/{juryMemberId}")
    public ResponseEntity<List<GradeDto>> getGradesByJuryMember(
            @PathVariable Long juryMemberId) {
        return ok(service.getGradesByJuryMember(juryMemberId));
    }

    /**
     * REST 2: View scores obtained by a participant from each jury member.
     * GET /api/grades/participant/{participantId}
     */
    @GetMapping("/participant/{participantId}")
    public ResponseEntity<List<GradeDto>> getGradesByParticipant(
            @PathVariable Long participantId) {
        return ok(service.getGradesByParticipant(participantId));
    }
}
