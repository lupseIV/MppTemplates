package mpp.model;

import jakarta.persistence.*;

@Entity
@Table(name = "guesses")
public class Guess implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne
    @JoinColumn(name = "guesser_id", nullable = false)
    private Player guesser;

    @ManyToOne
    @JoinColumn(name = "target_id", nullable = false)
    private Player target;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int round;

    @Column(nullable = false)
    private int points;

    public Guess() {}

    @Override
    public Long getId() { return id; }
    @Override
    public void setId(Long id) { this.id = id; }

    public Game getGame() { return game; }
    public void setGame(Game game) { this.game = game; }

    public Player getGuesser() { return guesser; }
    public void setGuesser(Player guesser) { this.guesser = guesser; }

    public Player getTarget() { return target; }
    public void setTarget(Player target) { this.target = target; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public int getRound() { return round; }
    public void setRound(int round) { this.round = round; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
}
