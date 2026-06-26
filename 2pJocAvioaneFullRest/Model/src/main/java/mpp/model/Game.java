package mpp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "games")
public class Game implements Identifiable<UUID> {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private GameState state;

    @OneToOne
    @JoinColumn(nullable = false, name= "player_1")
    private Player player1;

    @OneToOne
    @JoinColumn(nullable = false, name= "player_2")
    private Player player2;

    @OneToOne
    @JoinColumn(nullable = true, name= "winner")
    private Player winner;

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "game_id")
    private java.util.List<Choice> choices = new ArrayList<>();

    public Game() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        this.state = state;
    }

    public Player getPlayer1() {
        return player1;
    }

    public void setPlayer1(Player player1) {
        this.player1 = player1;
    }

    public Player getPlayer2() {
        return player2;
    }

    public void setPlayer2(Player player2) {
        this.player2 = player2;
    }

    public Player getWinner() {
        return winner;
    }

    public void setWinner(Player winner) {
        this.winner = winner;
    }

    public List<Choice> getChoices() {
        return choices;
    }

    public void setChoices(List<Choice> choices) {
        this.choices = choices;
    }
}
