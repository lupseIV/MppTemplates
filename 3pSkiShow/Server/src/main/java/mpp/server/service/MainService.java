package mpp.server.service;

import mpp.model.*;
import mpp.repository.GradeRepository;
import mpp.repository.JuryMemberRepository;
import mpp.repository.ParticipantRepository;
import mpp.server.service.dto.Event;
import mpp.server.service.dto.EventType;
import org.apache.coyote.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * MAIN GAME SERVICE — copy this, rename, and fill in your game logic.
 *
 * This is the ONLY file you rewrite per subject.
 * All other core services stay untouched.
 *
 * The only in-memory map is activeWebSockets (connected users).
 * All game state lives in the database.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   1. Constants: REQUIRED_PLAYERS, BOARD_SIZE, TOTAL_ROUNDS, etc.
 *   2. setupGame()         → load/create config after join
 *   3. processMove()       → ★ YOUR GAME LOGIC ★
 *   4. REST 1/2 methods    → add validation, custom filters
 *
 * ── SUPPORTED PATTERNS ──────────────────────────────────────────
 *   A. Sequential turns     → SIMULTANEOUS_MODE = false (default)
 *   B. Simultaneous choices → SIMULTANEOUS_MODE = true
 *   C. Config before start  → NEEDS_CONFIG = true
 *   D. Server deals hand    → configService.dealToPlayer() in setupGame()
 *   E. Max attempts         → MAX_ATTEMPTS != null
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);
    private final EventService eventService;
    private final ParticipantRepository participantRepository;
    private final GradeRepository gradeRepository;
    private final JuryMemberRepository juryMemberRepository;

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public MainService(EventService event, ParticipantRepository participantRepository, GradeRepository gradeRepository, JuryMemberRepository juryMemberRepository) {
        this.eventService = event;
        this.participantRepository = participantRepository;
        this.gradeRepository = gradeRepository;
        this.juryMemberRepository = juryMemberRepository;
    }

    // ── WebSocket session tracking ──────────────────────────────────────

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    //game logic
    @Transactional
    public List<ParticipantDto> findAll(){


        return participantRepository.findAll().stream().map(p -> new ParticipantDto(
                p.getId(),
                p.getFirstName(),
                p.getLastName(),
                p.getGradingStatus().toString(),
                gradeRepository.findParticipantScore(p.getId())
        )).toList();
    }

    @Transactional
    public List<ParticipantDto> findAllByStatus(String status) {
        return participantRepository.findByStatus(status).stream().map(p -> new ParticipantDto(
                p.getId(),
                p.getFirstName(),
                p.getLastName(),
                p.getGradingStatus().toString(),
                gradeRepository.findParticipantScore(p.getId())
        )).toList();
    }

    @Transactional
    public void newGrade(Long pid, String jury, int grade) throws BadRequestException{
        Participant participant = participantRepository.findById(pid).orElseThrow(() ->
            new BadRequestException("Participant with id " + pid + " not found")
        );

        if(participant.getGradingStatus() == GradingStatus.FINISHED){
            throw new BadRequestException("Participant with id " + pid + " has finished both jumps");
        }

        if(gradeRepository.isParticipantGradedByJury(pid, jury)){
            throw new BadRequestException("Participant with id " + pid + " has already been graded by jury member " + jury + " for this jump");
        }

        JuryMember juryMember = juryMemberRepository.findByUsername(jury).orElseThrow(() ->
            new BadRequestException("Jury member with username " + jury + " not found")
        );


        Grade newGrade = new Grade();
        newGrade.setJuryMember(juryMember);
        newGrade.setGrade(grade);
        newGrade.setParticipant(participant);

        gradeRepository.save(newGrade);
        participant.addGrade(newGrade);
        if(gradeRepository.isParticipantJumpFullyGraded(pid)){
           switch (participant.getGradingStatus()){
               case NO_JUMPS -> participant.setGradingStatus(GradingStatus.ONE_JUMP);
               case ONE_JUMP -> participant.setGradingStatus(GradingStatus.FINISHED);
           }
           eventService.broadcast(new Event<>(EventType.FULLY_GRADED_JUMP, new ParticipantDto(
                   participant.getId(),
                   participant.getFirstName(),
                   participant.getLastName(),
                   participant.getGradingStatus().toString(),
                   gradeRepository.findParticipantScore(participant.getId())
           )));
        }
        participantRepository.save(participant);
    }

    public record ParticipantDto(
            Long id,
            String firstName,
            String lastName,
            String gradingStatus,
            Long score
    ) {
    }

}
