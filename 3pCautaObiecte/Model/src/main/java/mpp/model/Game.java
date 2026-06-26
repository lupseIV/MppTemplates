package mpp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "games")
public class Game implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToMany(fetch = FetchType.EAGER,cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "game_id")
    private Set<PlayerConfig> playerConfigs = new LinkedHashSet<>();

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private GameStatus gameStatus = GameStatus.WAITING_FOR_PLAYERS;

    @Column(nullable = false)
    private int currentRound = 0;

    public GameStatus getGameStatus() {
        return gameStatus;
    }

    public void setGameStatus(GameStatus gameStatus) {
        this.gameStatus = gameStatus;
    }

    public Game() {
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public void setId(Long id) {
        this.id = id;
    }

    public Set<PlayerConfig> getPlayerConfigs() {
        return playerConfigs;
    }

    public void setPlayerConfigs(Set<PlayerConfig> playerConfigs) {
        this.playerConfigs = playerConfigs;
    }

    public void addPlayerConfig(PlayerConfig playerConfig){
        this.playerConfigs.add(playerConfig);
    }

    public void removePlayerConfig(PlayerConfig playerConfig){
        this.playerConfigs.remove(playerConfig);
    }

    public int getCurrentRound() { return currentRound; }
    public void setCurrentRound(int currentRound) { this.currentRound = currentRound; }
}
