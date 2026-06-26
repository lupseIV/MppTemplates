package domain;

import jakarta.persistence.*;
import lombok.*;

/**
 * Reusable Participant entity — for jury-type subjects.
 *
 * Covers: talent show, ice-skating, exam correction (corector), cercetasi.
 *
 * A Participant is someone being judged/evaluated (NOT the jury member).
 * The jury members score participants, and the participant's status
 * changes based on how many scores they've received.
 *
 * Status flow (talent show/ice-skating):
 *   NO_RESULTS → PENDING → FINISHED (with total score)
 *
 * Adapt per subject:
 *   - Ice-skating: status = NO_PRESENTATION_YET → PRESENTING → FINISHED
 *   - Talent show: status = NO_RESULTS → PENDING → total score
 *   - Exam correction: participant = lucrare (paper), status based on grades
 *   - Cercetasi: participant = child, tracking checkpoint passage
 *
 * NOTE: This entity uses ORM (JPA). JuryMember uses JDBC — see JuryMember.java.
 */
@Entity
@Table(name = "participants")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Participant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Participant's display name */
    @Column(nullable = false)
    private String name;

    /**
     * Current status.
     * Adapt values per subject:
     *   - "NO_RESULTS", "PENDING", "FINISHED"
     *   - "NO_PRESENTATION_YET", "PRESENTING", "FINISHED"
     *   - "NO_JUMPS", "FIRST_JUMP", "FINISHED"
     */
    @Column(nullable = false)
    @Builder.Default
    private String status = "NO_RESULTS";

    /** Total score across all jury members (null until all have scored) */
    private Double totalScore;

    /**
     * Number of jury members who have scored this participant.
     * When scoresReceived == totalJuryMembers → status becomes FINISHED.
     */
    @Builder.Default
    private Integer scoresReceived = 0;

    /**
     * For exam correction subjects: the paper ID (paperID).
     * Nullable — only used in corector subjects.
     */
    private Long paperId;
}
