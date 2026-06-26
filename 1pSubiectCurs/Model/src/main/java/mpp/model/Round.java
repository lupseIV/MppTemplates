package mpp.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable Round entity — tracks a single round within a game.
 *
 * Covers multi-round subjects: cauta obiecte (3 rounds), TOM (3 rounds),
 * ghiceste cuvantul, anagrame, razboi, etc.
 *
 * Adapt per subject:
 *   - Some games have no rounds (single continuous play) → don't use this
 *   - Store round-specific data: the letter chosen (TOM), the target word, etc.
 *   - Points earned this round are stored here
 *
 * For single-round games (avioane, X-O, memory), you can skip this entity
 * and track everything directly in Game + Choice.
 */
@Entity
@Table(name = "rounds")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Round implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Which game this round belongs to */
    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** Round number (1, 2, 3...) */
    @Column(nullable = false)
    private Integer roundNumber;

    /**
     * Round-specific data from server.
     * Adapt per subject:
     *   - TOM: the letter chosen by server (e.g. "A")
     *   - Ghiceste cuvantul: the target word pattern (e.g. "CVC")
     *   - Cauta obiecte: target player + position to guess
     *   - Anagrame: the letters given by server
     */
    @Column(name = "round_data")
    private String roundData;

    /** Points earned by player in this round */
    @Builder.Default
    private Integer points = 0;

    /** Optional description of what happened (for display) */
    private String description;

    /** Whether this round is completed */
    @Builder.Default
    private Boolean completed = false;

    /** Choices/moves made during this round */
    @OneToMany(mappedBy = "round", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Choice> choices = new ArrayList<>();
}