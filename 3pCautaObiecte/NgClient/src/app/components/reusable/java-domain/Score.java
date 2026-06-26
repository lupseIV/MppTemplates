package domain;

import jakarta.persistence.*;
import lombok.*;

/**
 * Score entity — a single score given by a jury member to a participant.
 *
 * Covers jury subjects: talent show, ice-skating, exam correction.
 *
 * Each jury member gives one score per participant (no duplicates).
 * After all jury members have scored → participant status becomes FINISHED
 * and totalScore is calculated.
 *
 * For exam correction (corector): score = nota (0-10), and the two
 * corector notes must differ by less than 1 point.
 */
@Entity
@Table(name = "scores",
       uniqueConstraints = @UniqueConstraint(
           columnNames = {"jury_member_id", "participant_id"}
       ))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Jury member ID (references jury_members table).
     * Stored as Long, NOT as @ManyToOne, because JuryMember uses JDBC.
     */
    @Column(name = "jury_member_id", nullable = false)
    private Long juryMemberId;

    /** The participant being scored */
    @ManyToOne
    @JoinColumn(name = "participant_id", nullable = false)
    private Participant participant;

    /** The score value (e.g. 0-10, or any range per subject) */
    @Column(nullable = false)
    private Double value;
}
