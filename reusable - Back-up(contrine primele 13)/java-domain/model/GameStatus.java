package mpp.model;

/**
 * Game lifecycle statuses.
 *
 * Adapt per subject:
 *   - Some subjects skip WAITING (single-player games start immediately)
 *   - Jury subjects use different statuses — see ParticipantStatus
 *   - Add custom values if needed (e.g. PAUSED, ROUND_ENDED)
 */
public enum GameStatus {
    /** Waiting for players to join */
    WAITING,

    /** Game is actively being played */
    IN_PROGRESS,

    /** Game has ended */
    FINISHED,

    /** Game was cancelled/abandoned */
    CANCELLED
}