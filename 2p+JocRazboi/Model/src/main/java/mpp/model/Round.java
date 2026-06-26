package mpp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "rounds")
public class Round implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int roundNumber;

    // Ce carte a jucat fiecare jucător în această rundă (username -> card)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "round_choices", joinColumns = @JoinColumn(name = "round_id"))
    @MapKeyColumn(name = "username")
    @Column(name = "card_played")
    private Map<String, String> playerChoices = new HashMap<>();

    // Cine a câștigat runda (sau "DRAW")
    private String roundWinner;

    // Cărțile câștigate în această rundă de câștigător
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "round_won_cards", joinColumns = @JoinColumn(name = "round_id"))
    @Column(name = "card_value")
    private List<String> wonCards = new ArrayList<>();

    public Round() {}

    public Round(int roundNumber, Map<String, String> playerChoices, String roundWinner, List<String> wonCards) {
        this.roundNumber = roundNumber;
        this.playerChoices = playerChoices;
        this.roundWinner = roundWinner;
        this.wonCards = wonCards;
    }

    @Override
    public Long getId() { return id; }

    @Override
    public void setId(Long id) { this.id = id; }

    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }

    public Map<String, String> getPlayerChoices() { return playerChoices; }
    public void setPlayerChoices(Map<String, String> playerChoices) { this.playerChoices = playerChoices; }

    public String getRoundWinner() { return roundWinner; }
    public void setRoundWinner(String roundWinner) { this.roundWinner = roundWinner; }

    public List<String> getWonCards() { return wonCards; }
    public void setWonCards(List<String> wonCards) { this.wonCards = wonCards; }
}
