package mpp.server;

import mpp.model.*;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.repository.PositionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Creates default test players on startup if they don't already exist.
 * alice / alice123  and  bob / bob123
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerRepository playerRepo;
    private final GameRepository gameRepo;
    private final PositionRepository positionRepo;
    private final ChoiceRepository choiceRepo;

    public DataInitializer(PlayerRepository playerRepo,
                           GameRepository gameRepo,
                           PositionRepository positionRepo,
                           ChoiceRepository choiceRepo) {
        this.playerRepo = playerRepo;
        this.gameRepo = gameRepo;
        this.positionRepo = positionRepo;
        this.choiceRepo = choiceRepo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Skip if data already exists
        if (!gameRepo.findAll().isEmpty()) {
            log.info("Data already exists, skipping initialization.");
            return;
        }

        log.info("Initializing baseline data for 'barcute' game...");

        // 1. Ensure core test players exist in the database
        Player alice = createIfAbsent("alice");
        Player bob = createIfAbsent("bob");
        Player bil = createIfAbsent("bil");
        Player tom = createIfAbsent("tom");

        // =========================================================================
        // MOCK SCENARIO 1: A active game currently IN_PROGRESS (Alice vs Bob)
        // =========================================================================
        Game activeGame = Game.builder()
                .status(GameStatus.IN_PROGRESS)
                .player1(alice)
                .player2(bob)
                .boardSize(4)
                .currentTurn("alice")
                .startedAt(LocalDateTime.now().minusMinutes(5))
                .build();
        activeGame = gameRepo.save(activeGame);

        // Define Alice's Boat: Horizontal on Row 0, spanning columns 0 and 1
        positionRepo.save(new Position(activeGame, 0, 0, "alice", "boat"));
        positionRepo.save(new Position(activeGame, 0, 1, "alice", "boat"));

        // Define Bob's Boat: Vertical on Column 3, spanning rows 2 and 3
        positionRepo.save(new Position(activeGame, 2, 3, "bob", "boat"));
        positionRepo.save(new Position(activeGame, 3, 3, "bob", "boat"));

        // Alice makes Move 1: Guesses Row 0, Col 0 on Bob's board -> MISS
        choiceRepo.save(Choice.builder()
                .game(activeGame)
                .player(alice)
                .row(0).col(0)
                .result("MISS")
                .build());

        // Bob makes Move 1: Guesses Row 0, Col 0 on Alice's board -> HIT!
        choiceRepo.save(Choice.builder()
                .game(activeGame)
                .player(bob)
                .row(0).col(0)
                .result("HIT")
                .build());


        // =========================================================================
        // MOCK SCENARIO 2: A completed historical game (Requirement 4 REST History)
        // Bil vs Tom, won by Bil.
        // =========================================================================
        Game finishedGame = Game.builder()
                .status(GameStatus.FINISHED)
                .player1(bil)
                .player2(tom)
                .boardSize(4)
                .currentTurn("bil")
                .winner("bil")
                .startedAt(LocalDateTime.now().minusMinutes(30))
                .finishedAt(LocalDateTime.now().minusMinutes(20))
                .duration(600) // 10 minutes duration
                .build();
        finishedGame = gameRepo.save(finishedGame);

        // Bil's boat placement configuration
        positionRepo.save(new Position(finishedGame, 1, 1, "bil", "boat"));
        positionRepo.save(new Position(finishedGame, 1, 2, "bil", "boat"));

        // Tom's boat placement configuration
        positionRepo.save(new Position(finishedGame, 2, 0, "tom", "boat"));
        positionRepo.save(new Position(finishedGame, 3, 0, "tom", "boat"));

        // --- Simulated Game Logs ---

        // Turn 1: Bil guesses (0,0) -> MISS
        choiceRepo.save(Choice.builder().game(finishedGame).player(bil).row(0).col(0).result("MISS").build());
        // Turn 1: Tom guesses (0,0) -> MISS
        choiceRepo.save(Choice.builder().game(finishedGame).player(tom).row(0).col(0).result("MISS").build());

        // Turn 2: Bil guesses (2,0) -> HIT! (First cell of Tom's boat found)
        choiceRepo.save(Choice.builder().game(finishedGame).player(bil).row(2).col(0).result("HIT").build());
        // Turn 2: Tom guesses (1,1) -> HIT! (First cell of Bil's boat found)
        choiceRepo.save(Choice.builder().game(finishedGame).player(tom).row(1).col(1).result("HIT").build());

        // Turn 3: Bil guesses (3,0) -> HIT! (Second cell of Tom's boat found -> Bil wins!)
        choiceRepo.save(Choice.builder().game(finishedGame).player(bil).row(3).col(0).result("HIT").build());

        log.info("Mock entities initialized successfully. Game histories populated.");
    }

    private Player createIfAbsent(String username) {
        return playerRepo.findByUsername(username).orElseGet(() -> {
            Player p = new Player();
            p.setUsername(username);
            Player saved = playerRepo.save(p);
            log.info("Created test player: {}", username);
            return saved;
        });
    }
}