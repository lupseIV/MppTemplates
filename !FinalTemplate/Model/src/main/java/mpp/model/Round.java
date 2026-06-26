package mpp.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "rounds")
@Data
@NoArgsConstructor
public class Round implements Identifiable<Long>{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "game_id")
    private Game game;

    @ManyToOne(optional = false)
    @JoinColumn(name = "player_id")
    private Player player;

    private int roundNumber; // e.g., 1, 2, ... M

    // Game 1: The chosen letter or Game 2: The rolled number / position
    private String roundContextKey;

    // Game 1: Player's raw input answers or Game 2: Selected configuration item representation
    private String playerSubmission;

    private int pointsEarned; // Computed server-side after round evaluation

}