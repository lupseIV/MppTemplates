package mpp.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

/**
 * A single (row, col) position belonging to a game.
 *
 * Use for ANY grid position data:
 *   - Ship/boat cells (avioane, barcute)
 *   - Object positions (cauta obiecte)
 *   - Trap/pit positions (groapa, capcane)
 *   - Target position (indiciu)
 *   - Marked positions during gameplay
 *
 * The 'owner' field identifies WHO this position belongs to:
 *   - "player1", "player2", "ana", "ion" — a specific player's objects
 *   - "trap", "pit" — environment hazards
 *   - "target" — the position to find
 *   - null — general game position
 *
 * The 'label' field adds extra meaning:
 *   - "ship", "boat", "object", "trap", "target"
 *   - Or the indiciu text: "Mergi la usa 4!"
 */
@Entity
@Table(name = "positions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Position implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Column(name = "row_pos", nullable = false)
    private Integer row;

    @Column(name = "col_pos", nullable = false)
    private Integer col;

    /** Who owns this position: "player1", "ana", "trap", "target", etc. */
    private String owner;

    /** Optional label: "ship", "Mergi la usa 4!", "object", etc. */
    private String label;

    /** Convenience constructor without id */
    public Position(Game game, int row, int col, String owner) {
        this.game = game;
        this.row = row;
        this.col = col;
        this.owner = owner;
    }

    public Position(Game activeGame, int i, int i1, String alice, String boat) {
        this.game = activeGame;
        this.row = i;
        this.col = i1;
        this.owner = alice;
        this.label = boat;
    }
}