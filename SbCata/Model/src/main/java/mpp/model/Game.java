package mpp.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reusable Game entity — the central object for all game subjects.
 *
 * Config data is stored via OneToMany relations:
 *   - positions → grid positions (ships, traps, objects, targets)
 *   - configItems → non-positional data (cards, letters, words)
 *
 * Adapt per subject:
 *   - 1-player: only player1, player2 is null (or "COMPUTER")
 *   - 2-player: player1 + player2
 *   - 3+ player: use the players list
 */
@Entity
@Table(name = "games")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Game implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private GameStatus status = GameStatus.WAITING;


    @ManyToMany
    @JoinTable(
            name = "game_players",
            joinColumns = @JoinColumn(name = "game_id"),
            inverseJoinColumns = @JoinColumn(name = "player_id")
    )
    @Builder.Default
    private List<Player> players = new ArrayList<>();


    /** Current round (for multi-round games) */
    @Builder.Default
    private Integer currentRound = 1;

    /** Total rounds */
    @Builder.Default
    private Integer totalRounds = 3;

    /** Whose turn: player alias or null */
    private String currentTurn;

    /** Max attempts per player (null = unlimited). For Indiciu(4), Memory(10), etc. */
    private Integer maxAttempts;

    /** Winner alias (null if not finished or draw) */
    private String winner;

    // --- Timing ---

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    private Integer duration;

    // --- Config: OneToMany ---

    /** Grid positions: ships, traps, objects, targets */
    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Position> positions = new ArrayList<>();

    /** Non-positional config: cards, letters, words */
    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ConfigItem> configItems = new ArrayList<>();

    // --- Game data: OneToMany ---

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Round> rounds = new ArrayList<>();

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Choice> choices = new ArrayList<>();

    // --- Helper methods ---

    public void finish() {
        this.finishedAt = LocalDateTime.now();
        this.status = GameStatus.FINISHED;
        if (this.startedAt != null) {
            this.duration = (int) java.time.Duration.between(startedAt, finishedAt).getSeconds();
        }
    }

    public boolean isPlayerTurn(String alias) {
        return alias != null && alias.equals(this.currentTurn);
    }

    /** Get all positions owned by a specific player */
    public List<Position> getPositionsFor(String owner) {
        return positions.stream()
                .filter(p -> owner.equals(p.getOwner()))
                .collect(Collectors.toList());
    }

    /** Check if (row, col) is a position for the given owner */
    public boolean hasPositionAt(int row, int col, String owner) {
        return positions.stream()
                .anyMatch(p -> p.getRow() == row && p.getCol() == col && owner.equals(p.getOwner()));
    }



    /** Add a position to the game */
    public void addPosition(int row, int col, String owner) {
        positions.add(new Position(this, row, col, owner));
    }

}