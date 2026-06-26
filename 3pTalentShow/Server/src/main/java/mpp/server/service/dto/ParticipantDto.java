package mpp.server.service.dto;

import mpp.model.Grade;
import mpp.model.GradingStatus;
import mpp.model.Participant;

public class ParticipantDto {

    private Long id;
    private String firstName;
    private String lastName;
    private String gradingStatus;
    private Integer totalScore;

    public ParticipantDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getGradingStatus() { return gradingStatus; }
    public void setGradingStatus(String gradingStatus) { this.gradingStatus = gradingStatus; }

    public Integer getTotalScore() { return totalScore; }
    public void setTotalScore(Integer totalScore) { this.totalScore = totalScore; }

    public static ParticipantDto fromEntity(Participant participant) {
        ParticipantDto dto = new ParticipantDto();
        dto.setId(participant.getId());
        dto.setFirstName(participant.getFirstName());
        dto.setLastName(participant.getLastName());
        dto.setGradingStatus(participant.getGradingStatus().name());

        if (participant.getGradingStatus() == GradingStatus.FULLY_GRADED
                && participant.getGrades() != null) {
            dto.setTotalScore(
                participant.getGrades().stream()
                    .mapToInt(Grade::getGrade)
                    .sum()
            );
        }
        return dto;
    }
}
