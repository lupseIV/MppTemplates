package mpp.model;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "choices")
public class Choice implements Identifiable<UUID>{

    @Id
    @GeneratedValue(strategy = jakarta.persistence.GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private int rowPosition;

    @Column(nullable = false)
    private int columnPosition;

    @OneToOne
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(nullable = false)
    private boolean isPlane;

    public int getRowPosition() {
        return rowPosition;
    }

    public void setRowPosition(int rowPosition) {
        this.rowPosition = rowPosition;
    }

    public int getColumnPosition() {
        return columnPosition;
    }

    public void setColumnPosition(int columnPosition) {
        this.columnPosition = columnPosition;
    }

    public Player getPlayer() {
        return player;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    public boolean isPlane() {
        return isPlane;
    }

    public void setPlane(boolean plane) {
        isPlane = plane;
    }

    public Choice() {
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public void setId(UUID id) {
        this.id = id;
    }
}
