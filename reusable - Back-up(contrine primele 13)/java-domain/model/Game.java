package mpp.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Reusable Game entity — the central object for all game subjects.
 *
 * Covers: avioane, barcute, cauta obiecte, X-O, groapa, capcane,
 * indiciu, memory, ghiceste cuvantul, anagrame, TOM, razboi, etc.
 *
 * Adapt per subject:
 *   - 1-player games: only player1 is set, player2 is null (or "COMPUTER")
 *   - 2-player games: both player1 and player2
 *   - 3+ player games: use the players list instead
 *   - Status values: adapt the GameStatus enum
 *   - Add subject-specific fields (e.g. boardSize, totalRounds)
 */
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

    // --- Players ---

    @ManyToOne
    @JoinColumn(name = "player1_id")
    private Player player1;

    @ManyToOne
    @JoinColumn(name = "player2_id")
    private Player player2;

    /** For 3+ player games */
    @ManyToMany
    @JoinTable(
            name = "game_players",
            joinColumns = @JoinColumn(name = "game_id"),
            inverseJoinColumns = @JoinColumn(name = "player_id")
    )
    @Builder.Default
    private List<Player> players = new ArrayList<>();

    // --- Game settings ---

    /** Grid size (3, 4, 5, 10...) — null if no grid */
    private Integer boardSize;

    /** Current round (for multi-round games) */
    @Builder.Default
    private Integer currentRound = 1;

    /** Total rounds */
    @Builder.Default
    private Integer totalRounds = 3;

    /** Whose turn: player alias or null */
    private String currentTurn;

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

    /** Get config items for a specific owner */
    public List<ConfigItem> getItemsFor(String owner) {
        return configItems.stream()
                .filter(i -> owner.equals(i.getOwner()))
                .collect(Collectors.toList());
    }

    /** Get unused config items for a specific owner */
    public List<ConfigItem> getUnusedItemsFor(String owner) {
        return configItems.stream()
                .filter(i -> owner.equals(i.getOwner()) && !Boolean.TRUE.equals(i.getUsed()))
                .collect(Collectors.toList());
    }

    /** Add a position to the game */
    public void addPosition(int row, int col, String owner) {
        positions.add(new Position(this, row, col, owner));
    }

    /** Add a config item to the game */
    public void addItem(String value, String owner) {
        configItems.add(new ConfigItem(this, value, owner));
    }
}