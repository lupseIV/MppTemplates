package mpp.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "grades")
@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"juryMember", "participant"})
@EqualsAndHashCode(exclude = {"juryMember", "participant"})
public class Grade implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "jury_member_id")
    private JuryMember juryMember;

    @ManyToOne
    @JoinColumn(name = "participant_id")
    private Participant participant;

    private int grade;
}
