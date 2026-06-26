package mpp.server;

import mpp.model.GradingStatus;
import mpp.model.JuryMember;
import mpp.model.Participant;
import mpp.repository.JuryMemberRepository;
import mpp.repository.ParticipantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final JuryMemberRepository juryRepo;
    private final ParticipantRepository participantRepo;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(JuryMemberRepository juryRepo,
                           ParticipantRepository participantRepo,
                           PasswordEncoder passwordEncoder) {
        this.juryRepo = juryRepo;
        this.participantRepo = participantRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // 3 jury members
        createJuryIfAbsent("alice", "alice123");
        createJuryIfAbsent("bob",   "bob123");
        createJuryIfAbsent("charlie", "charlie123");

        // Seed participants if none exist
        if (participantRepo.findAll().isEmpty()) {
            createParticipant("Ion",    "Popescu");
            createParticipant("Maria",  "Ionescu");
            createParticipant("Andrei", "Vasile");
            createParticipant("Elena",  "Dumitru");
            createParticipant("Mihai",  "Stanescu");
            log.info("Seeded 5 participants");
        }
    }

    private void createJuryIfAbsent(String username, String rawPassword) {
        if (juryRepo.findByUsername(username).isEmpty()) {
            JuryMember j = new JuryMember();
            j.setUsername(username);
            j.setPassword(passwordEncoder.encode(rawPassword));
            juryRepo.save(j);
            log.info("Created jury member: {}", username);
        }
    }

    private void createParticipant(String firstName, String lastName) {
        Participant p = new Participant();
        p.setFirstName(firstName);
        p.setLastName(lastName);
        p.setGradingStatus(GradingStatus.NO_RESULTS);
        participantRepo.save(p);
    }
}
