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
    /** Game is actively being played */
    NOT_STARTED,

    /** Game has ended */
    PLAYING,

    /** Game was cancelled/abandoned */
    FINISHED
}