package mpp.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;


@Entity
@Table(name = "participants")
@Data
@NoArgsConstructor
public class Participant  implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;
    private String lastName;


    @OneToOne(mappedBy = "participant", fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Paper paper;
}
