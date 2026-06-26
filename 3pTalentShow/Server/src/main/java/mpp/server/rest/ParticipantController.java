package mpp.server.rest;


import mpp.server.service.MainService;
import mpp.server.service.RoleBasedGameService;
import mpp.server.service.dto.ParticipantDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/participants")
public class ParticipantController extends BaseRestController{

    private MainService service;

    public ParticipantController(MainService service) {
        this.service = service;
    }

    @GetMapping()
    private ResponseEntity<List<ParticipantDto>> getParticipants(){
        return ok(service.getParticipantsDto());
    }

}
