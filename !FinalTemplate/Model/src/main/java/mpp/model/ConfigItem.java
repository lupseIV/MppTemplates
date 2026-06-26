package mpp.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "config_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConfigItem implements Identifiable<Long> {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // First Subject: "Țări", Second Subject: "Config_N_2"
    @Column(nullable = false)
    private String categoryOrType;

    // First Subject: "România", Second Subject: "10, 20, 5, 15"
    @Column(nullable = false)
    private String contentValue;

    private int points;

}