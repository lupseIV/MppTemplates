package mpp.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private GameStatus status = GameStatus.NOT_STARTED;

    // --- Players ---
    /** For 3+ player games */
    @ManyToMany(fetch = FetchType.EAGER)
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
    // --- Config: OneToMany ---
    /** Non-positional config: cards, letters, words */
    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Builder.Default
    private List<ConfigItem> configItems = new ArrayList<>();

    // --- Game data: OneToMany ---

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true,fetch = FetchType.EAGER)
    @Builder.Default
    private List<Round> rounds = new ArrayList<>();

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true,fetch = FetchType.EAGER)
    @Builder.Default
    private List<Choice> choices = new ArrayList<>();

    // --- Helper methods ---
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

    public void addRound(){
        rounds.add(new Round(this, currentRound));
        currentRound++;
    }

    public List<Choice> getChoicesFor(String username){
        return choices.stream().filter(c -> c.getPlayer().getUsername().equals(username)).collect(Collectors.toList());
    }
}