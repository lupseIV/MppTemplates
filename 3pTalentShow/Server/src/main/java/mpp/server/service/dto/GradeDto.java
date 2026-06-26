package mpp.server.service.dto;

import mpp.model.Grade;

public class GradeDto {

    private Long id;
    private String juryMemberUsername;
    private String participantFirstName;
    private String participantLastName;
    private int grade;

    public GradeDto() {}

    public static GradeDto fromEntity(Grade grade) {
        GradeDto dto = new GradeDto();
        dto.setId(grade.getId());
        dto.setJuryMemberUsername(grade.getJuryMember().getUsername());
        dto.setParticipantFirstName(grade.getParticipant().getFirstName());
        dto.setParticipantLastName(grade.getParticipant().getLastName());
        dto.setGrade(grade.getGrade());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getJuryMemberUsername() { return juryMemberUsername; }
    public void setJuryMemberUsername(String juryMemberUsername) { this.juryMemberUsername = juryMemberUsername; }
    public String getParticipantFirstName() { return participantFirstName; }
    public void setParticipantFirstName(String participantFirstName) { this.participantFirstName = participantFirstName; }
    public String getParticipantLastName() { return participantLastName; }
    public void setParticipantLastName(String participantLastName) { this.participantLastName = participantLastName; }
    public int getGrade() { return grade; }
    public void setGrade(int grade) { this.grade = grade; }
}
