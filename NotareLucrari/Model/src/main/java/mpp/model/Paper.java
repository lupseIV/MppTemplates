package mpp.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "grades")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Paper implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "organizer_id")
    private Organizer organizer;

    @OneToOne
    @JoinColumn(name = "participant_id", unique = true)
    private Participant participant;


    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Getter
    @Setter
    private GradingStatus gradingStatus = GradingStatus.PENDING;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name="paper_grades",
            joinColumns = @JoinColumn(name = "paper_id")
    )
    @MapKeyJoinColumn(name = "jury_member_id") // Maps the Organizer key to this column
    @Column(name = "grade_value") // Maps the Integer value to this column
    private Map<Organizer, Integer> grades = new HashMap<>();


}
