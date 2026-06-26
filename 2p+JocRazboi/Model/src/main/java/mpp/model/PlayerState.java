package mpp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "player_states")
public class PlayerState implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    private int score = 0;

    // Stored as comma-separated string to avoid Cartesian product with the other @ElementCollection
    @Column(name = "initial_cards")
    private String initialCardsRaw = "";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "player_cards", joinColumns = @JoinColumn(name = "player_state_id"))
    @Column(name = "card_value")
    private List<String> cards = new ArrayList<>();

    private String chosenCard;

    public void setId(Long id) {
        this.id = id;
    }

    public String getChosenCard() {
        return chosenCard;
    }

    public void setChosenCard(String chosenCard) {
        this.chosenCard = chosenCard;
    }

    public PlayerState() {}

    public PlayerState(String username, List<String> cards) {
        this.username = username;
        this.cards = new ArrayList<>(cards);
        this.initialCardsRaw = String.join(",", cards);
    }

    public List<String> getInitialCards() {
        if (initialCardsRaw == null || initialCardsRaw.isEmpty()) return List.of();
        return Arrays.asList(initialCardsRaw.split(","));
    }

    public void setInitialCards(List<String> initialCards) {
        this.initialCardsRaw = String.join(",", initialCards);
    }

    // Getter-e și Setter-e
    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public List<String> getCards() { return cards; }
    public void setCards(List<String> cards) { this.cards = cards; }
}