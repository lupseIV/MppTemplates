package mpp.server.service.dto;

public record ParticipantDto(
        Long id,
        String status,
        String grader1,
        String grader2
) {
}
