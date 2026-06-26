package mpp.server;

import mpp.model.*;
import mpp.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Creates test players and a sample finished game on startup.
 *
 * Players: alice/alice123, bob/bob123, charlie/charlie123, diana/diana123
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerRepository playerRepo;
    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;
    private final ConfigItemRepository configItemRepo;
    private final RoundRepository roundRepo;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(PlayerRepository playerRepo,
                           GameRepository gameRepo,
                           ChoiceRepository choiceRepo,
                           ConfigItemRepository configItemRepo,
                           RoundRepository roundRepo,
                           PasswordEncoder passwordEncoder) {
        this.playerRepo = playerRepo;
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
        this.configItemRepo = configItemRepo;
        this.roundRepo = roundRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Create test players
        Player alice   = createIfAbsent("alice",   "alice123");
        Player bob     = createIfAbsent("bob",     "bob123");
        Player charlie = createIfAbsent("charlie", "charlie123");
        Player diana   = createIfAbsent("diana",   "diana123");

        // Create a sample finished game so REST stats endpoint has data
        if (gameRepo.findByStatus(GameStatus.FINISHED).isEmpty()) {
            createSampleGame(alice, bob);
        }
    }

    private Player createIfAbsent(String username, String rawPassword) {
        return playerRepo.findByUsername(username).orElseGet(() -> {
            Player p = new Player();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            p = playerRepo.save(p);
            log.info("Created test player: {}", username);
            return p;
        });
    }

    private void createSampleGame(Player p1, Player p2) {
        Game game = Game.builder()
                .status(GameStatus.FINISHED)
                .player1(p1)
                .player2(p2)
                .currentRound(1)
                .totalRounds(1)
                .winner(p1.getUsername())
                .startedAt(LocalDateTime.now().minusMinutes(5))
                .finishedAt(LocalDateTime.now())
                .duration(300)
                .build();
        game = gameRepo.save(game);
        game.getPlayers().add(p1);
        game.getPlayers().add(p2);
        gameRepo.update(game);

        // Sample config items (dealt cards/letters)
        for (String val : List.of("A", "K", "7", "9")) {
            ConfigItem item = ConfigItem.builder()
                    .game(game).value(val).owner(p1.getUsername()).used(true).build();
            configItemRepo.save(item);
        }
        for (String val : List.of("Q", "J", "8", "6")) {
            ConfigItem item = ConfigItem.builder()
                    .game(game).value(val).owner(p2.getUsername()).used(true).build();
            configItemRepo.save(item);
        }

        // Sample round
        Round round = Round.builder()
                .game(game).roundNumber(1).completed(true).points(3).build();
        round = roundRepo.save(round);

        // Sample choices
        choiceRepo.save(Choice.builder()
                .game(game).player(p1).round(round)
                .value("A").result("WIN").points(3).build());
        choiceRepo.save(Choice.builder()
                .game(game).player(p2).round(round)
                .value("Q").result("LOSE").points(0).build());

        log.info("Created sample finished game: id={}", game.getId());
    }
}
