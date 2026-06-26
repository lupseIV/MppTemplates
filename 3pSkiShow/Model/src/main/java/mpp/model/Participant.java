package mpp.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.Set;


@Entity
@Table(name = "participants")
@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "grades")
@EqualsAndHashCode(exclude = "grades")
public class Participant  implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;
    private String lastName;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private GradingStatus gradingStatus = GradingStatus.NO_JUMPS;

    @OneToMany(mappedBy = "participant", fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<Grade> grades;

    public void addGrade(Grade grade) {
        grades.add(grade);
    }
}
