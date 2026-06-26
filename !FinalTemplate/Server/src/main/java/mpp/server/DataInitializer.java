package mpp.server;

import mpp.model.Game;
import mpp.model.Player;
import mpp.model.Round;
import mpp.repository.ConfigItemRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates default test players on startup if they don't already exist.
 * alice / alice123  and  bob / bob123
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerRepository playerRepo;
//    private final PasswordEncoder passwordEncoder;
    private final ConfigItemRepository configItemRepository;
    private final GameRepository gameRepository;
    private final RoundRepository roundRepository;

    public DataInitializer(PlayerRepository playerRepo, ConfigItemRepository configItemRepository, GameRepository gameRepository, RoundRepository roundRepository) {
        this.playerRepo = playerRepo;
//        this.passwordEncoder = passwordEncoder;
        this.configItemRepository = configItemRepository;
        this.gameRepository = gameRepository;
        this.roundRepository = roundRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        createIfAbsent("alice", "alice123");
        createIfAbsent("bob",   "bob123");
        createIfAbsent("bil",   "bil123");
        createIfAbsent("tom",   "tom123");

        seedGameConfigurations();

        createGameIfAbsent();
    }

    public void createGameIfAbsent() {
        // Query if there is already an uncompleted active game match in play
        List<Game> activeGames = gameRepository.findByIsFinishedFalse();

        if (activeGames.isEmpty()) {
            log.info("[STARTUP] No active matches found in DB. Seeding mock active Game...");

            // 1. Create and Save the Game Shell
            Game defaultGame = new Game();
            defaultGame.setTotalRounds(2); // Match runs for 3 total rounds
            defaultGame.setFinished(true); // Keeps the game active so players can "reconnect"

            // Target layout choice context (e.g., Matrix Grid or Category choice)
            // Let's use the balanced grid layout string asset as our active configuration
            defaultGame.setActiveConfigValue("10,20,15|5,30,10|25,15,20");

            // Fetch our default seeded startup players
            Player alice = playerRepo.findByUsername("alice").orElse(null);
            Player bob = playerRepo.findByUsername("bob").orElse(null);

            List<Player> starterPlayers = new ArrayList<>();
            if (alice != null) starterPlayers.add(alice);
            if (bob != null) starterPlayers.add(bob);
            defaultGame.setPlayers(starterPlayers);

            // Save the game instance first to generate its primary key ID
            defaultGame = gameRepository.save(defaultGame);

            // 2. Mock Round 1 Submissions (As if Round 1 was already played out)
            if (alice != null && bob != null) {
                log.info("[STARTUP] Injecting completed turn history for Round 1...");

                // Alice's Turn for Round 1
                Round aliceRound1 = new Round();
                aliceRound1.setGame(defaultGame);
                aliceRound1.setPlayer(alice);
                aliceRound1.setRoundNumber(1);
                aliceRound1.setRoundContextKey("10,20,15|5,30,10|25,15,20"); // Config used during this turn
                aliceRound1.setPlayerSubmission("0,1"); // Alice picked coordinate row 0, col 1 (Points: 20)
                aliceRound1.setPointsEarned(20); // Sever calculated score
                roundRepository.save(aliceRound1);

                // Bob's Turn for Round 1
                Round bobRound1 = new Round();
                bobRound1.setGame(defaultGame);
                bobRound1.setPlayer(bob);
                bobRound1.setRoundNumber(1);
                bobRound1.setRoundContextKey("10,20,15|5,30,10|25,15,20");
                bobRound1.setPlayerSubmission("1,1"); // Bob picked coordinate row 1, col 1 (Points: 30)
                bobRound1.setPointsEarned(30);
                roundRepository.save(bobRound1);

                // 3. Mock Round 2 In-Progress State
                // Let's pretend Alice has submitted her move for Round 2, but we are still waiting on Bob!
                Round aliceRound2 = new Round();
                aliceRound2.setGame(defaultGame);
                aliceRound2.setPlayer(alice);
                aliceRound2.setRoundNumber(2);
                aliceRound2.setRoundContextKey("10,20,15|5,30,10|25,15,20");
                aliceRound2.setPlayerSubmission("2,0"); // Alice picks coordinate row 2, col 0 (Points: 25)
                aliceRound2.setPointsEarned(0); // Left at 0 because the round isn't fully completed/evaluated yet
                roundRepository.save(aliceRound2);

                log.info("[STARTUP] Game state is now live at Round 2 (Waiting on Bob's move).");
            }

        } else {
            log.info("[STARTUP] Active match room context already exists (ID: {}). Skipping seeding.",
                    activeGames.getFirst().getId());
        }
    }

    private void seedGameConfigurations() {
        // ═════════════════════════════════════════════════════════════════════════
        // SUBJECT VARIANT 1: CATEGORIES & WORDS (e.g., "Țări, Orașe, Ape")
        // ═════════════════════════════════════════════════════════════════════════
        createConfigIfAbsent("TARI_A", "Anam,Angola,Austria,Australia,Argentina", 10);
        createConfigIfAbsent("TARI_M", "Moldova,Maroc,Monaco,Malta,Malaezia", 10);
        createConfigIfAbsent("TARI_R", "Romania,Rusia,Ruanda,Regatul Unit", 10);

        createConfigIfAbsent("ORASE_C", "Cluj-Napoca,Constanta,Craiova,Calarasi", 10);
        createConfigIfAbsent("ORASE_B", "Bucuresti,Brasov,Braila,Buzau,Bistrita", 10);

        // ═════════════════════════════════════════════════════════════════════════
        // SUBJECT VARIANT 2: DENSE MATRIX GRID DESIGNS (Strategy 1: "1,2|3,4")
        // ═════════════════════════════════════════════════════════════════════════
        // Layout 1: A standard balanced 3x3 point distribution board
        createConfigIfAbsent("GRID_LAYOUT_BALANCED", "10,20,15|5,30,10|25,15,20", 0);

        // Layout 2: High stakes grid map layout (High numbers vs 0 point traps)
        createConfigIfAbsent("GRID_LAYOUT_HIGH_STAKES", "50,0,0|0,100,0|0,0,75", 0);

        // Layout 3: Flat simple 2x2 board layout (For testing small N setups fast)
        createConfigIfAbsent("GRID_LAYOUT_MINI", "5,10|15,20", 0);
    }

    private void createConfigIfAbsent(String categoryOrType, String contentValue, int points) {
        if (configItemRepository.findByCategoryOrType(categoryOrType).isEmpty()) {
            mpp.model.ConfigItem item = new mpp.model.ConfigItem();
            item.setCategoryOrType(categoryOrType);
            item.setContentValue(contentValue);
            item.setPoints(points);

            configItemRepository.save(item);
            log.info("Persisted startup configuration ruleset: [{}]", categoryOrType);
        }
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
//            p.setPassword(passwordEncoder.encode(rawPassword));
            playerRepo.save(p);
            log.info("Created test player: {}", username);
        }
    }
}
