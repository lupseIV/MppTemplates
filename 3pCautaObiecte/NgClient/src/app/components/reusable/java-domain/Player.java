package domain;

import jakarta.persistence.*;
import lombok.*;

/**
 * Reusable Player/User entity.
 * Used in EVERY subject — both game and jury types.
 *
 * Adapt per subject:
 *   - Game subjects: player who joins games, has an alias
 *   - Jury subjects: acts as the authenticated jury member (but jury member
 *     itself uses JDBC, not ORM — see JuryMember.java)
 *   - Cercetasi: acts as the checkpoint responsible person
 *
 * The 'alias' field is the public display name used in leaderboards.
 * The 'username'/'password' are for authentication (login).
 */
@Entity
@Table(name = "players")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Login username — unique */
    @Column(nullable = false, unique = true)
    private String username;

    /** Login password (plain for exam, hash in production) */
    @Column(nullable = false)
    private String password;

    /**
     * Public display name / alias shown in leaderboard.
     * Some subjects use this as the game identifier.
     * If not needed separately, default to username.
     */
    @Column(nullable = false)
    private String alias;
}
