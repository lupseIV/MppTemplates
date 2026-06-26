package mpp.server;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.model.Player;
import mpp.repository.ConfigItemRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Random;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final Random random = new Random();

    private final PlayerRepository playerRepo;
    private final GameRepository gameRepo;
    private final ConfigItemRepository configItemRepo;

    public DataInitializer(PlayerRepository playerRepo,
                           GameRepository gameRepo,
                           ConfigItemRepository configItemRepo) {
        this.playerRepo = playerRepo;
        this.gameRepo = gameRepo;
        this.configItemRepo = configItemRepo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        createIfAbsent("alice");
        createIfAbsent("bob");
        createIfAbsent("bil");
        createIfAbsent("tom");

        List<Game> seedGames = gameRepo.findByStatus(GameStatus.CANCELLED);
        if (seedGames.isEmpty()) {
            Game seedGame = Game.builder()
                    .status(GameStatus.CANCELLED)
                    .boardSize(0)
                    .totalRounds(0)
                    .build();
            seedGame = gameRepo.save(seedGame);
            log.info("Seed game created: id={}", seedGame.getId());

            // Configs for N=2 (4 values each)
            addConfig(seedGame, "config_1", List.of(10, 20, 5, 15));
            addConfig(seedGame, "config_2", List.of(25, 5, 30, 10));
            addConfig(seedGame, "config_3", List.of(8, 12, 18, 22));
            addConfig(seedGame, "config_4", List.of(15, 30, 5, 20));
            addConfig(seedGame, "config_5", List.of(24, 12, 5, 6));

            // Configs for N=3 (6 values each)
            addConfig(seedGame, "config_6", List.of(10, 20, 5, 20, 15, 30));
            addConfig(seedGame, "config_7", List.of(5, 25, 10, 30, 15, 20));
            addConfig(seedGame, "config_8", List.of(12, 8, 22, 18, 28, 14));
            addConfig(seedGame, "config_9", List.of(30, 10, 5, 25, 20, 15));
            addConfig(seedGame, "config_10", List.of(7, 14, 21, 28, 35, 42));

            log.info("Seed configurations created");
        }
    }

    private void createIfAbsent(String username) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
            playerRepo.save(p);
            log.info("Created test player: {}", username);
        }
    }

    private void addConfig(Game seedGame, String owner, List<Integer> values) {
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value(String.valueOf(values.get(i)))
                    .numericValue(values.get(i))
                    .owner(owner)
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }
    }

    public static <T> List<T> randomSubset(List<T> list, int count) {
        List<T> copy = new java.util.ArrayList<>(list);
        Collections.shuffle(copy, random);
        return copy.subList(0, Math.min(count, copy.size()));
    }

    public static int randomInt(int min, int max) {
        return random.nextInt(max - min + 1) + min;
    }
}
