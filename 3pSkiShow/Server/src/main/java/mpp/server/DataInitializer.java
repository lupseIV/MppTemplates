package mpp.server;

import mpp.model.Grade;
import mpp.model.JuryMember;
import mpp.model.Participant;
import mpp.repository.JuryMemberRepository;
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

    private final JuryMemberRepository userRepo;
    private final ParticipantRepository participantRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(JuryMemberRepository playerRepo, ParticipantRepository participantRepository, PasswordEncoder passwordEncoder) {
        this.userRepo = playerRepo;
        this.participantRepository = participantRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        createIfAbsent("alice", "alice123", "lungime saritura");
        createIfAbsent("bob",   "bob123", "stilul sarituri");
        createIfAbsent("bil",   "bil123", "aterizare");

//        var p1 = new Participant();
//        p1.setFirstName("John1");
//        p1.setLastName("Doe1");
//
//
//
//        participantRepository.save(p1);
//
//
//        var p2 = new Participant();
//        p2.setFirstName("John2");
//        p2.setLastName("Doe2");
//        participantRepository.save(p2);
//
//
//        var p3 = new Participant();
//        p3.setFirstName("John3");
//        p3.setLastName("Doe3");
//        participantRepository.save(p3);
    }

    private void createGrades(Participant p, Grade g){

    }

    private void createIfAbsent(String username, String rawPassword, String tip) {
        if (userRepo.findByUsername(username).isEmpty()) {
            JuryMember p = new JuryMember();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            p.setCategory(tip);
            userRepo.save(p);
            log.info("Created test player: {}", username);
        }
    }
}
