package mpp.server;

import mpp.model.ConfigItem;
import mpp.model.Game;
import mpp.model.GameStatus;
import mpp.model.Player;
import mpp.repository.ConfigItemRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.server.service.MainService;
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
    private final MainService mainService;

    public DataInitializer(PlayerRepository playerRepo,
                           GameRepository gameRepo,
                           ConfigItemRepository configItemRepo, MainService mainService) {
        this.playerRepo = playerRepo;
        this.gameRepo = gameRepo;
        this.configItemRepo = configItemRepo;
        this.mainService = mainService;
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
                    .totalRounds(mainService.getREQUIRED_PLAYERS())
                    .build();
            seedGame = gameRepo.save(seedGame);
            log.info("Seed game created: id={}", seedGame.getId());

            // Configs for N=2 (4 values each)
            addConfig(seedGame, "tari", List.of("Romania","Germania","Ungaria","Italia","Spania"));
            addConfig(seedGame, "orase", List.of("Oradea","Cluj","Bucuresti","Berlin","Madrid"));
            addConfig(seedGame, "ape", List.of("Dunare","Volga","Marea Neagra","Nil","Amazon"));
            addConfig(seedGame, "munti", List.of("Carpati","Bucegi","Everest"));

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

    private void addConfig(Game seedGame, String owner, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .categoryItems(values)
                    .categoryName(owner)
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
