package mpp.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "config_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigItem implements Identifiable<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    private String value;

    @Column(name = "numeric_value")
    private Double numericValue;

    private String owner;

    @Builder.Default
    private Boolean used = false;

    @Column(name = "item_order")
    private Integer order;
}
