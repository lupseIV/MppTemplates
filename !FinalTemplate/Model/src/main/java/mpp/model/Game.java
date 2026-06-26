package mpp.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "games")
@Data
@NoArgsConstructor
public class Game implements Identifiable<Long>{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int totalRounds; // The variable 'M' or 'N' configured at startup
    private boolean isFinished = false;

    @ManyToMany(fetch = FetchType.EAGER) // EAGER ensures players are loaded instantly when fetching the game
    @JoinTable(
            name = "game_players",
            joinColumns = @JoinColumn(name = "game_id"),
            inverseJoinColumns = @JoinColumn(name = "player_id")
    )
    private List<Player> players = new ArrayList<>();

    // Bidirectional mapping makes retrieving history for REST (1) trivial
    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<Round> rounds = new ArrayList<>();

    String activeConfigValue;
}