package domain;

import jakarta.persistence.*;
import lombok.*;

/**
 * Reusable LeaderboardEntry — stores finalized game results in the clasament.
 *
 * Covers all game subjects that display a leaderboard/clasament.
 * Created when a game finishes, one entry per player per game.
 *
 * Adapt columns per subject:
 *   - Some show duration (seconds)
 *   - Some show number of attempts
 *   - Some show date/time of game start
 *   - Sorting: usually by score DESC, then by duration ASC
 */
@Entity
@Table(name = "leaderboard")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaderboardEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Reference to the game */
    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** Reference to the player */
    @ManyToOne
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    /** Player alias (denormalized for easy display) */
    @Column(nullable = false)
    private String alias;

    /** Total score achieved */
    @Column(nullable = false)
    @Builder.Default
    private Integer score = 0;

    /** Game duration in seconds (nullable) */
    private Integer duration;

    /** Number of attempts/guesses (nullable) */
    private Integer attempts;

    /**
     * Position in leaderboard (calculated, not stored — or store for caching).
     * Use @Transient if you calculate it on the fly.
     */
    @Transient
    private Integer position;
}
