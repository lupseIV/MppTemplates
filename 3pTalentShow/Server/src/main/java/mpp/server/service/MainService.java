package mpp.server.service;

import mpp.model.Grade;
import mpp.model.GradingStatus;
import mpp.model.JuryMember;
import mpp.model.Participant;
import mpp.repository.GradeRepository;
import mpp.repository.JuryMemberRepository;
import mpp.repository.ParticipantRepository;
import mpp.server.service.dto.GradeDto;
import mpp.server.service.dto.ParticipantDto;
import mpp.server.service.dto.ParticipantUpdateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final ParticipantRepository participantRepo;
    private final GradeRepository gradeRepo;
    private final JuryMemberRepository juryMemberRepo;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${game.player-count:3}")
    private int jurySize;

    public MainService(ParticipantRepository participantRepo,
                       GradeRepository gradeRepo,
                       JuryMemberRepository juryMemberRepo,
                       SimpMessagingTemplate messagingTemplate) {
        this.participantRepo = participantRepo;
        this.gradeRepo = gradeRepo;
        this.juryMemberRepo = juryMemberRepo;
        this.messagingTemplate = messagingTemplate;
    }

    // ── Participant list ────────────────────────────────────────────────────

    public List<ParticipantDto> getParticipantsDto() {
        return participantRepo.findAll().stream()
                .map(ParticipantDto::fromEntity)
                .toList();
    }

    // ── Add grade ───────────────────────────────────────────────────────────

    /**
     * Adds a grade from a jury member to a participant.
     * Checks for duplicates, persists, updates status, broadcasts to all.
     *
     * @throws IllegalStateException if already graded by this member
     * @throws IllegalArgumentException if participant not gradeable
     */
    public void addGrade(String juryUsername, Long participantId, int score) {
        JuryMember jury = juryMemberRepo.findByUsername(juryUsername)
                .orElseThrow(() -> new IllegalArgumentException("Unknown jury member: " + juryUsername));

        Participant participant = participantRepo.findById(participantId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown participant: " + participantId));

        // Only allow grading if status is NO_RESULTS or PENDING
        if (participant.getGradingStatus() == GradingStatus.FULLY_GRADED) {
            throw new IllegalStateException("Participant " + participant.getFirstName()
                    + " " + participant.getLastName() + " is already fully graded");
        }

        // Duplicate check
        if (gradeRepo.existsByJuryMemberIdAndParticipantId(jury.getId(), participantId)) {
            throw new IllegalStateException("You already submitted a grade for "
                    + participant.getFirstName() + " " + participant.getLastName());
        }

        // Persist grade
        Grade grade = new Grade();
        grade.setJuryMember(jury);
        grade.setParticipant(participant);
        grade.setGrade(score);
        gradeRepo.save(grade);
        log.info("{} graded {} {} with {}", juryUsername,
                participant.getFirstName(), participant.getLastName(), score);

        // Update participant status
        long gradeCount = gradeRepo.findByParticipantId(participantId).size();
        if (gradeCount >= jurySize) {
            participant.setGradingStatus(GradingStatus.FULLY_GRADED);
        } else {
            participant.setGradingStatus(GradingStatus.PENDING);
        }
        participantRepo.update(participant);

        // Broadcast updated participant to ALL connected jury members
        ParticipantDto updatedDto = ParticipantDto.fromEntity(participant);
        // re-read to get fresh grades set for totalScore calculation
        Participant refreshed = participantRepo.findById(participantId).orElse(participant);
        ParticipantDto freshDto = ParticipantDto.fromEntity(refreshed);

        messagingTemplate.convertAndSend("/topic/updates",
                ParticipantUpdateEvent.of(freshDto));
    }

    // ── REST: grades by jury member ─────────────────────────────────────────

    public List<GradeDto> getGradesByJuryMember(Long juryMemberId) {
        return gradeRepo.findByJuryMemberId(juryMemberId).stream()
                .map(GradeDto::fromEntity)
                .toList();
    }

    // ── REST: grades by participant ─────────────────────────────────────────

    public List<GradeDto> getGradesByParticipant(Long participantId) {
        return gradeRepo.findByParticipantId(participantId).stream()
                .map(GradeDto::fromEntity)
                .toList();
    }
}
