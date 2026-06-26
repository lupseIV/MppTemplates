package mpp.server;

import mpp.model.GradingStatus;
import mpp.model.Organizer;
import mpp.model.Paper;
import mpp.model.Participant;
import mpp.repository.OrganizerRepository;
import mpp.repository.ParticipantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates default test players on startup if they don't already exist.
 * alice / alice123  and  bob / bob123
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final OrganizerRepository repo;
    private final ParticipantRepository participantRepository;

    public DataInitializer(OrganizerRepository repo, ParticipantRepository participantRepository) {
        this.repo = repo;
        this.participantRepository = participantRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        createIfAbsent("alice", "alice123");
        createIfAbsent("bob",   "bob123");
        createIfAbsent("bil",   "bil123");
        createIfAbsent("tom",   "tom123");

        // ── Participant 1 Setup ───────────────────────────────────────
        var p1 = new Participant();
        p1.setFirstName("John1");
        p1.setLastName("Doe1");

        var paper1 = new Paper();
        paper1.setGradingStatus(GradingStatus.PENDING); // Fix: Provide non-null enum default

        // Fix: Link BOTH sides of the bi-directional OneToOne relation
        p1.setPaper(paper1);        // Sets inverse side
        paper1.setParticipant(p1);  // Sets owning side (assigns foreign key)

        // ── Participant 2 Setup ───────────────────────────────────────
        var p2 = new Participant();
        p2.setFirstName("John2");
        p2.setLastName("Doe2");

        var paper2 = new Paper();
        paper2.setGradingStatus(GradingStatus.PENDING); // Fix: Provide non-null enum default

        // Fix: Link BOTH sides
        p2.setPaper(paper2);        // Sets inverse side
        paper2.setParticipant(p2);  // Sets owning side (assigns foreign key)

        // Persist records
        // Note: Make sure Participant.java has `cascade = CascadeType.ALL` on its @OneToOne field.
        // Otherwise, call a dedicated paper repository to save the papers first!
        participantRepository.save(p1);
        participantRepository.save(p2);

        participantRepository.save(p1);
        participantRepository.save(p2);
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (repo.findByUsername(username).isEmpty()) {
            Organizer p = new Organizer();
            p.setUsername(username);
            repo.save(p);
            log.info("Created test organizer: {}", username);
        }
    }
}
