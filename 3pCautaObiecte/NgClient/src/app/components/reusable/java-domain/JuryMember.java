package domain;

/**
 * JuryMember — plain POJO, NO JPA annotations.
 *
 * Per exam requirement: "Pentru o entitate (exceptand membrul juriului)
 * se va folosi un instrument ORM" — the jury member entity must use
 * JDBC, NOT ORM/JPA.
 *
 * Use JuryMemberJdbcDao.java for database operations.
 *
 * Covers: talent show, ice-skating — any subject with a jury of 3 members.
 *
 * Each jury member is responsible for a specific aspect:
 *   - Ice-skating: technical execution, jump length, jump style, landing
 *   - Talent show: different scoring criteria
 */
public class JuryMember {

    private Long id;

    /** Login username */
    private String username;

    /** Login password */
    private String password;

    /**
     * The aspect this jury member is responsible for.
     * Examples: "Technical Execution", "Artistic Impression", "Jump Style"
     */
    private String aspect;

    // --- Constructors ---

    public JuryMember() {}

    public JuryMember(Long id, String username, String password, String aspect) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.aspect = aspect;
    }

    // --- Getters & Setters (no Lombok since this is plain POJO for JDBC) ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getAspect() { return aspect; }
    public void setAspect(String aspect) { this.aspect = aspect; }

    @Override
    public String toString() {
        return "JuryMember{id=" + id + ", username='" + username + "', aspect='" + aspect + "'}";
    }
}
