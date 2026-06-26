package mpp.server.service.dto;

public record GuessRequestDto(
        Long gameId,
        String guesserUsername,
        String targetUsername,
        int position
) {}
