package mpp.model;


import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Reusable Choice/Move entity — a single player action in a game.
 *
 * This is the most versatile entity. It captures ANY action a player takes:
 *   - Grid guess: row=2, col=3, result="HIT"
 *   - Card pick: value="7", result="WIN"
 *   - Letter guess: value="A", result="CORRECT"
 *   - Word submission: value="car", result="MATCH"
 *   - Score submission (jury): value="8.5", result="ACCEPTED"
 *   - Position proposal: row=1, col=5, result="CLOSE"
 *
 * Adapt per subject by using the right combination of fields.
 * Not all fields are needed for every subject.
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

    // --- Position-based choices (grid games) ---

    /** Row position (0-indexed). For grid games: avioane, cauta obiecte, X-O, etc. */
    @Column(name = "row_pos")
    private Integer row;

    /** Column position (0-indexed) */
    @Column(name = "col_pos")
    private Integer col;

    // --- Value-based choices (card/letter/word games) ---

    /**
     * The value submitted by the player.
     * Adapt per subject:
     *   - Card game: "7", "K", "A"
     *   - Letter guess: "A"
     *   - Word game: "car", "aer"
     *   - TOM: "Romania" (country name)
     *   - Score (jury): "8.5"
     *   - Position as string: "2,3"
     */
    @Column(name = "choice_value")
    private String value;

    /**
     * Optional second value (for subjects needing two inputs).
     *   - TOM: country + city + sea (use value + extraValue + extraValue2)
     *   - Cauta obiecte: target player alias
     */
    @Column(name = "extra_value")
    private String extraValue;

    // --- Result ---

    /**
     * Result of this choice after server validation.
     * Common values: "HIT", "MISS", "CORRECT", "WRONG", "CLOSE",
     * "WIN", "LOSE", "ACCEPTED", "DUPLICATE_ERROR"
     */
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