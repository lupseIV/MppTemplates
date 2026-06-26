package mpp.model;

import jakarta.persistence.*;

import java.util.*;

@Entity
@Table(name = "player_configs")
public class PlayerConfig implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "player_id")
    private Player player;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "player_positions", joinColumns = @JoinColumn(name = "config_id"))
    @Column(name = "position_value")
    private Set<Integer> positions = new LinkedHashSet<>();

    public PlayerConfig() {
    }

    public Player getPlayer() {
        return player;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    public Set<Integer> getPositions() {
        return positions;
    }

    public void setPositions(Set<Integer> positions) {
        this.positions = positions;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        PlayerConfig config = (PlayerConfig) o;
        return Objects.equals(id, config.id) && Objects.equals(player, config.player) && Objects.equals(positions, config.positions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, player, positions);
    }
}
