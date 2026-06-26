package mpp.model;


import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single config item belonging to a game — letters, cards, words, etc.
 *
 * Use for ANY non-positional game data:
 *   - Cards dealt (razboi): value="K", numericValue=13, owner="player1"
 *   - Letters (TOM, anagrame): value="A", owner=null
 *   - Words (ghiceste cuvantul): value="car", owner="server"
 *   - Memory tiles: value="cat", numericValue=0 (pair index)
 *
 * The 'owner' field identifies who received this item:
 *   - "player1", "ana" — dealt to a specific player
 *   - "server" — server-side data
 *   - null — shared/general
 *
 * The 'numericValue' gives a weight when items have scores:
 *   - Card game: A=14, K=13, Q=12, J=11, 10=10, etc.
 *   - Letter game: associated number per letter
 */
@Entity
@Table(name = "config_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigItem implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** The item value: "A", "7", "car", "aer", etc. */
    @Column(name = "item_value", nullable = false)
    private String value;

    /** Optional numeric value/weight (card strength, letter score, etc.) */
    private Integer numericValue;

    /** Who this item belongs to: "player1", "ana", "server", null */
    private String owner;

    /** Optional ordering (e.g. position in hand, deal order) */
    @Column(name = "item_order")
    private Integer order;

    /** Whether this item has been used/played */
    @Builder.Default
    private Boolean used = false;

    /** Convenience constructor */
    public ConfigItem(Game game, String value, String owner) {
        this.game = game;
        this.value = value;
        this.owner = owner;
        this.used = false;
    }
}