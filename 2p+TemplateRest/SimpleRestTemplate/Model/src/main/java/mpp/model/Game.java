package mpp.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Game entity — the central object for all game subjects.
 * Uses configItems for cards/letters/words, rounds for multi-round games.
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

    /** Config items: cards, letters, words */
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

    /** Add a config item to the game */
    public void addItem(String value, String owner) {
        configItems.add(new ConfigItem(this, value, owner));
    }
}