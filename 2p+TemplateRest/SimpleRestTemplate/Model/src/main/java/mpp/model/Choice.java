package mpp.model;


import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Choice/Move entity — a single player action in a game.
 * Captures card picks, letter guesses, word submissions, etc.
 */
@Entity
@Table(name = "choices")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Choice implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Which game this choice belongs to */
    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** Which round (nullable — some games have no rounds) */
    @ManyToOne
    @JoinColumn(name = "round_id")
    private Round round;

    /** Who made this choice */
    @ManyToOne
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    // --- Value-based choices (card/letter/word games) ---

    /** The value submitted: card "7", letter "A", word "car", etc. */
    @Column(name = "choice_value")
    private String value;

    /** Optional second value (e.g. target player alias, extra context) */
    @Column(name = "extra_value")
    private String extraValue;

    // --- Result ---

    /** Result after server validation: "CORRECT", "WRONG", "WIN", "LOSE", etc. */
    private String result;

    /** Points earned/lost from this specific choice */
    @Builder.Default
    private Integer points = 0;

    /** When this choice was made */
    @Builder.Default
    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Order within the round/game (for replay or display) */
    @Column(name = "choice_order")
    private Integer order;
}