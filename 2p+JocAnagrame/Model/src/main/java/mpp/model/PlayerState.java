package mpp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "player_states")
public class PlayerState implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    private int score = 0;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "player_initial_letters", joinColumns = @JoinColumn(name = "player_state_id"))
    @Column(name = "letter")
    private List<String> initialLetters = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "player_letters", joinColumns = @JoinColumn(name = "player_state_id"))
    @Column(name = "letter")
    private List<String> letters = new ArrayList<>();

    private String chosenWord;

    public PlayerState(String username, List<String> randomCards) {
        this.username = username;
        this.initialLetters = randomCards;
        this.letters = new ArrayList<>(randomCards);
    }

    public void setId(Long id) {
        this.id = id;
    }

    public List<String> getInitialLetters() {
        return initialLetters;
    }

    public void setInitialLetters(List<String> initialLetters) {
        this.initialLetters = initialLetters;
    }

    public String getChosenWord() {
        return chosenWord;
    }

    public void setChosenWord(String chosenLetter) {
        this.chosenWord = chosenLetter;
    }

    public PlayerState() {
    }


    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public List<String> getLetters() {
        return letters;
    }

    public void setLetters(List<String> letters) {
        this.letters = letters;
    }
}