package mpp.server.service.dto;

public record PlayWordRequest(
        String username,
        String guessedWord
) {
}
