package mpp.model;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "choices")
public class Choice implements Identifiable<UUID> {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(nullable = false)
    private boolean isPlane;

    @OneToOne
    @JoinColumn(name = "plane_owner_id")
    private Player planeOwner;

    @Column
    private int row;

    @Column(name = "col_pos")
    private int col;

    public Choice() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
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

    public Player getPlaneOwner() {
        return planeOwner;
    }

    public void setPlaneOwner(Player planeOwner) {
        this.planeOwner = planeOwner;
    }

    public int getRow() {
        return row;
    }

    public void setRow(int row) {
        this.row = row;
    }

    public int getCol() {
        return col;
    }

    public void setCol(int col) {
        this.col = col;
    }
}
