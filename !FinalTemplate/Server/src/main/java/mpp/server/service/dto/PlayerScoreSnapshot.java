package mpp.server.service.dto;

// Tiny supporting record embedded in the same file to save writing time
public record PlayerScoreSnapshot(String username, String submission, int pointsEarned) {}
