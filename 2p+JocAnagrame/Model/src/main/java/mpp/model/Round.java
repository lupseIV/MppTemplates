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

    private String targetWord;

    // Ce cuvant a ghicit fiecare jucator in aceasta runda (username -> word)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "round_choices", joinColumns = @JoinColumn(name = "round_id"))
    @MapKeyColumn(name = "username")
    @Column(name = "guessed_word")
    private Map<String, String> playerChoices = new HashMap<>();

    // Punctele obtinute de fiecare jucator in aceasta runda
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "round_scores", joinColumns = @JoinColumn(name = "round_id"))
    @MapKeyColumn(name = "username")
    @Column(name = "round_score")
    private Map<String, Integer> roundScores = new HashMap<>();

    public Round() {}

    public Round(int roundNumber, String targetWord, Map<String, String> playerChoices, Map<String, Integer> roundScores) {
        this.roundNumber = roundNumber;
        this.targetWord = targetWord;
        this.playerChoices = playerChoices;
        this.roundScores = roundScores;
    }

    @Override
    public Long getId() { return id; }

    @Override
    public void setId(Long id) { this.id = id; }

    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }

    public String getTargetWord() { return targetWord; }
    public void setTargetWord(String targetWord) { this.targetWord = targetWord; }

    public Map<String, String> getPlayerChoices() { return playerChoices; }
    public void setPlayerChoices(Map<String, String> playerChoices) { this.playerChoices = playerChoices; }

    public Map<String, Integer> getRoundScores() { return roundScores; }
    public void setRoundScores(Map<String, Integer> roundScores) { this.roundScores = roundScores; }
}
