package mpp.server;

import mpp.model.*;
import mpp.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * ══════════════════════════════════════════════════════════════════
 * DATA INITIALIZER — seeds test data on startup.
 *
 * HOW TO USE:
 *   1. Uncomment ONE of the seed methods in run()
 *   2. Adapt field names/values to your exam subject
 *   3. Delete the DB file before restarting to get fresh data
 *
 * REUSABLE HELPERS at the bottom:
 *   - createPlayers(count)           → creates player1..playerN
 *   - createPlayersWithNames(names)  → creates named players
 *   - seedCategories(categories)     → inserts category ConfigItems on a "seed" game
 *   - seedAnswers(category, answers) → inserts answer ConfigItems with points
 *   - seedGrid(rows, cols, positions)→ inserts Position entities
 *   - seedConfigValues(configs)      → inserts numbered configurations
 *   - randomSubset(list, count)      → picks N random elements
 *   - randomValues(count, min, max)  → generates N random integers
 * ══════════════════════════════════════════════════════════════════
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final PlayerRepository playerRepo;
    private final GameRepository gameRepo;
    private final ConfigItemRepository configItemRepo;
    private final PositionRepository positionRepo;
    private final PasswordEncoder passwordEncoder;

    /** Seed game used to store reference data (categories, answers, etc.) */
    private Game seedGame;

    public DataInitializer(PlayerRepository playerRepo,
                           GameRepository gameRepo,
                           ConfigItemRepository configItemRepo,
                           PositionRepository positionRepo,
                           PasswordEncoder passwordEncoder) {
        this.playerRepo = playerRepo;
        this.gameRepo = gameRepo;
        this.configItemRepo = configItemRepo;
        this.positionRepo = positionRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // ── Always create test players ──────────────────────────────
        createPlayers(4);  // creates player1/pass1 .. player4/pass4

        // ── Uncomment ONE seed method below based on your subject ────

        seedForCategories();    // TOM, quiz, trivia — categories + answers
        // seedForValues();     // Mutari, cards — numbered configurations
        // seedForGrid();       // Battleship, find objects — grid positions
        // seedForLetters();    // Anagrams, word games — letter pools
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SEED VARIANT A: Categories + Answers (TOM, quiz, trivia)
    //  ConfigItem: value=answer, numericValue=points, owner=categoryName
    // ══════════════════════════════════════════════════════════════════════

    private void seedForCategories() {
        initSeedGame();

        // ── Define categories ───────────────────────────────────────
        seedCategories(List.of("Tari", "Orase", "Ape", "Munti", "Animale", "Flori", "Obiecte"));

        // ── Seed 5 answers per letter per category ──────────────────
        // Format: seedAnswers(category, letter, answer, points)
        // Keep max 5 per letter as the exam requires

        // Letter A
        seedAnswers("Tari", List.of("Albania", "Austria", "Argentina", "Australia", "Andorra"), 10);
        seedAnswers("Orase", List.of("Arad", "Alba Iulia", "Ankara", "Atena", "Amsterdam"), 10);
        seedAnswers("Ape", List.of("Arges", "Amazon", "Amur", "Adriatica", "Azov"), 10);
        seedAnswers("Munti", List.of("Alpi", "Altai", "Anzi", "Apuseni", "Atlas"), 10);
        seedAnswers("Animale", List.of("Arici", "Albatros", "Anaconda", "Antilopa", "Alpaca"), 10);

        // Letter B
        seedAnswers("Tari", List.of("Brazilia", "Bulgaria", "Belgia", "Bolivia", "Bahamas"), 10);
        seedAnswers("Orase", List.of("Brasov", "Bucuresti", "Berlin", "Barcelona", "Bruxelles"), 10);
        seedAnswers("Ape", List.of("Buzau", "Baltica", "Bosfor", "Bega", "Bahluet"), 10);
        seedAnswers("Munti", List.of("Bucegi", "Banat", "Buzau", "Bihor", "Blanc"), 10);
        seedAnswers("Animale", List.of("Barza", "Bizon", "Bufnita", "Broasca", "Balena"), 10);

        // Letter C
        seedAnswers("Tari", List.of("Canada", "China", "Chile", "Cuba", "Cipru"), 10);
        seedAnswers("Orase", List.of("Cluj", "Constanta", "Craiova", "Caracal", "Chicago"), 10);
        seedAnswers("Ape", List.of("Cris", "Caspica", "Congo", "Colorado", "Cernica"), 10);
        seedAnswers("Munti", List.of("Carpati", "Calimani", "Ceahlau", "Caucaz", "Cozia"), 10);
        seedAnswers("Animale", List.of("Caine", "Cal", "Caprioara", "Crocodil", "Camila"), 10);

        // Letter D
        seedAnswers("Tari", List.of("Danemarca", "Dominica"), 10);
        seedAnswers("Orase", List.of("Deva", "Dubai", "Dublin", "Dresda", "Dallas"), 10);
        seedAnswers("Ape", List.of("Dunare", "Don", "Dambovita", "Drava", "Dundee"), 10);

        // Letter M
        seedAnswers("Tari", List.of("Mexic", "Maroc", "Malta", "Mongolia", "Moldova"), 10);
        seedAnswers("Orase", List.of("Madrid", "Milano", "Miami", "Munchen", "Moscova"), 10);
        seedAnswers("Ape", List.of("Mures", "Mediterana", "Mississippi", "Marna", "Moselle"), 10);
        seedAnswers("Munti", List.of("Maramures", "Mehedinti", "McKinley", "Matterhorn", "Mogosoaia"), 10);

        // Letter R
        seedAnswers("Tari", List.of("Romania", "Rusia", "Rwanda"), 10);
        seedAnswers("Orase", List.of("Roma", "Riga", "Resita", "Ramnicu Valcea", "Rostock"), 10);
        seedAnswers("Ape", List.of("Rin", "Raul Mare", "Ron", "Raba", "Raut"), 10);

        // Letter S
        seedAnswers("Tari", List.of("Spania", "Suedia", "Serbia", "Slovacia", "Slovenia"), 10);
        seedAnswers("Orase", List.of("Sibiu", "Suceava", "Sevilla", "Stockholm", "Sofia"), 10);
        seedAnswers("Ape", List.of("Siret", "Somes", "Sena", "Salaj", "Styx"), 10);
        seedAnswers("Munti", List.of("Semenic", "Sinai", "Sierra Nevada", "Sureanu", "Snagov"), 10);

        // Letter T
        seedAnswers("Tari", List.of("Turcia", "Tunisia", "Tailanda", "Taiwan", "Togo"), 10);
        seedAnswers("Orase", List.of("Timisoara", "Tulcea", "Torino", "Tokyo", "Toronto"), 10);
        seedAnswers("Ape", List.of("Tisa", "Tamisa", "Tigru", "Teleorman", "Trotus"), 10);

        log.info("Seeded categories + answers for TOM-style game");
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SEED VARIANT B: Numbered Configurations (Mutari, card values)
    //  ConfigItem: value="cfg0_pos0", numericValue=20, owner="config_0"
    // ══════════════════════════════════════════════════════════════════════

    private void seedForValues() {
        initSeedGame();

        // Pre-generate some configurations for different player counts
        // Each config has 2*N values

        // For N=2 players (4 values each)
        seedConfigValues("config_2p_0", List.of(10, 20, 5, 15));
        seedConfigValues("config_2p_1", List.of(8, 25, 12, 18));
        seedConfigValues("config_2p_2", List.of(30, 5, 10, 20));

        // For N=3 players (6 values each)
        seedConfigValues("config_3p_0", List.of(10, 20, 5, 20, 15, 30));
        seedConfigValues("config_3p_1", List.of(8, 25, 12, 18, 7, 22));
        seedConfigValues("config_3p_2", List.of(15, 10, 25, 5, 20, 30));

        // For N=4 players (8 values each)
        seedConfigValues("config_4p_0", List.of(10, 20, 5, 15, 25, 8, 30, 12));
        seedConfigValues("config_4p_1", List.of(22, 11, 18, 7, 28, 14, 9, 33));
        seedConfigValues("config_4p_2", List.of(5, 35, 10, 20, 15, 25, 8, 30));

        log.info("Seeded numbered configurations for value-based game");
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SEED VARIANT C: Grid Positions (battleship, find objects, traps)
    //  Position: row, col, owner, label
    // ══════════════════════════════════════════════════════════════════════

    private void seedForGrid() {
        initSeedGame();

        int gridSize = 5;

        // ── Preset grid layouts you can pick from ───────────────────

        // Layout 1: ships (3 cells each, 2 ships)
        seedPositions("ship_layout_1", List.of(
                new int[]{0, 0}, new int[]{0, 1}, new int[]{0, 2},  // horizontal ship
                new int[]{2, 3}, new int[]{3, 3}, new int[]{4, 3}   // vertical ship
        ));

        // Layout 2: scattered objects
        seedPositions("objects_layout_1", List.of(
                new int[]{1, 1}, new int[]{3, 0}, new int[]{0, 4},
                new int[]{4, 2}, new int[]{2, 3}
        ));

        // Layout 3: traps/pits
        seedPositions("traps_layout_1", List.of(
                new int[]{1, 2}, new int[]{3, 1}, new int[]{2, 4}
        ));

        // Layout 4: diagonal pattern
        seedPositions("diagonal_1", List.of(
                new int[]{0, 0}, new int[]{1, 1}, new int[]{2, 2},
                new int[]{3, 3}, new int[]{4, 4}
        ));

        // ── Random grid generator (use at runtime) ──────────────────
        // For random positions, call randomPositions(gridSize, count) in setupGame()

        log.info("Seeded grid layouts for grid-based game");
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SEED VARIANT D: Letter Pools (anagrams, word games)
    //  ConfigItem: value="A", numericValue=pointValue, owner="letters"
    // ══════════════════════════════════════════════════════════════════════

    private void seedForLetters() {
        initSeedGame();

        // Romanian Scrabble-style letter distribution with point values
        Map<String, Integer> letterPoints = new LinkedHashMap<>();
        letterPoints.put("A", 1);  letterPoints.put("B", 9);  letterPoints.put("C", 1);
        letterPoints.put("D", 2);  letterPoints.put("E", 1);  letterPoints.put("F", 8);
        letterPoints.put("G", 9);  letterPoints.put("H", 10); letterPoints.put("I", 1);
        letterPoints.put("J", 10); letterPoints.put("K", 10); letterPoints.put("L", 1);
        letterPoints.put("M", 4);  letterPoints.put("N", 1);  letterPoints.put("O", 1);
        letterPoints.put("P", 2);  letterPoints.put("Q", 10); letterPoints.put("R", 1);
        letterPoints.put("S", 1);  letterPoints.put("T", 1);  letterPoints.put("U", 1);
        letterPoints.put("V", 8);  letterPoints.put("W", 10); letterPoints.put("X", 10);
        letterPoints.put("Y", 10); letterPoints.put("Z", 10);

        List<String> letters = new ArrayList<>(letterPoints.keySet());
        List<Integer> points = new ArrayList<>(letterPoints.values());

        for (int i = 0; i < letters.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value(letters.get(i))
                    .numericValue(points.get(i))
                    .owner("letters")
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }

        // Also seed some valid words for validation
        List<String> words = List.of(
                "CAR", "MARE", "SARE", "TARE", "PARE", "CASA", "MASA",
                "AER", "APE", "ARC", "AUR", "BAT", "BOL", "BUN",
                "CER", "COS", "DAR", "DOS", "ERA", "FAT", "FIR",
                "GAS", "HOL", "ION", "JOC", "LAC", "MAR", "NOR",
                "ORA", "PAS", "RAU", "SAT", "TOR", "URN", "VAS", "ZAR",
                "ARTA", "BINE", "CURS", "DRUM", "ELAN", "FILM",
                "GRUP", "HORA", "IARNA", "JUNGLA", "LUNA", "MUNTE"
        );

        for (int i = 0; i < words.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value(words.get(i))
                    .owner("words")
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }

        log.info("Seeded letter pool + valid words for word-based game");
    }

    // ══════════════════════════════════════════════════════════════════════
    //  REUSABLE HELPERS — call these from your seed methods or setupGame()
    // ══════════════════════════════════════════════════════════════════════

    // ── Player creation ─────────────────────────────────────────────────

    /**
     * Creates playerN / passN for N = 1..count.
     * Safe to call multiple times — skips existing players.
     */
    private void createPlayers(int count) {
        for (int i = 1; i <= count; i++) {
            createIfAbsent("player" + i, "pass" + i);
        }
    }

    /**
     * Creates players with specific usernames. Password = username + "123".
     */
    private void createPlayersWithNames(List<String> names) {
        for (String name : names) {
            createIfAbsent(name, name + "123");
        }
    }

    private void createIfAbsent(String username, String rawPassword) {
        if (playerRepo.findByUsername(username).isEmpty()) {
            Player p = new Player();
            p.setUsername(username);
            p.setPassword(passwordEncoder.encode(rawPassword));
            playerRepo.save(p);
            log.info("Created test player: {} / {}", username, rawPassword);
        }
    }

    // ── Seed game (reference data container) ────────────────────────────

    /**
     * Creates a FINISHED "seed" game to hold reference data (categories, letters, etc.).
     * This game is never played — it's just a container for ConfigItems and Positions.
     * Query seed data with: configItemRepo.findByGameIdAndOwner(seedGame.getId(), "category_name")
     */
    private void initSeedGame() {
        if (seedGame != null) return;

        // Check if seed game already exists
        List<Game> finished = gameRepo.findByStatus(GameStatus.FINISHED);
        for (Game g : finished) {
            if ("SEED".equals(g.getWinner())) {
                seedGame = g;
                log.info("Using existing seed game: id={}", seedGame.getId());
                return;
            }
        }

        seedGame = Game.builder()
                .status(GameStatus.FINISHED)
                .winner("SEED")
                .totalRounds(0)
                .currentRound(0)
                .build();
        seedGame = gameRepo.save(seedGame);
        log.info("Created seed game: id={}", seedGame.getId());
    }

    /**
     * Returns the seed game ID. Use in MainService to query reference data.
     * Example: configItemRepo.findByGameIdAndOwner(getSeedGameId(), "Tari")
     */
    public Long getSeedGameId() {
        if (seedGame == null) initSeedGame();
        return seedGame.getId();
    }

    // ── Category seeding ────────────────────────────────────────────────

    /**
     * Stores category names as ConfigItems with owner="categories".
     * Use in setupGame() to pick random categories:
     *   List<ConfigItem> allCats = configItemRepo.findByGameIdAndOwner(seedGameId, "categories");
     *   Collections.shuffle(allCats);
     *   List<String> picked = allCats.subList(0, M+1).stream().map(ConfigItem::getValue).toList();
     */
    private void seedCategories(List<String> categories) {
        for (int i = 0; i < categories.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value(categories.get(i))
                    .owner("categories")
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }
        log.info("Seeded {} categories", categories.size());
    }

    /**
     * Stores answers for a category. Each answer gets the same point value.
     * Owner = category name, so you can query: findByGameIdAndOwner(seedId, "Tari")
     *
     * To check an answer at runtime:
     *   List<ConfigItem> valid = configItemRepo.findByGameIdAndOwner(seedId, "Tari");
     *   boolean correct = valid.stream().anyMatch(i -> i.getValue().equalsIgnoreCase(answer));
     */
    private void seedAnswers(String category, List<String> answers, int points) {
        for (int i = 0; i < answers.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value(answers.get(i))
                    .numericValue(points)
                    .owner(category)
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }
    }

    // ── Configuration seeding (value lists) ─────────────────────────────

    /**
     * Stores a numbered configuration as ConfigItems.
     * owner = config name (e.g. "config_2p_0"), value = position label, numericValue = the value.
     *
     * To load at runtime:
     *   List<ConfigItem> cfg = configItemRepo.findByGameIdAndOwner(seedId, "config_3p_0");
     *   List<Integer> values = cfg.stream().map(ConfigItem::getNumericValue).toList();
     */
    private void seedConfigValues(String configName, List<Integer> values) {
        for (int i = 0; i < values.size(); i++) {
            ConfigItem item = ConfigItem.builder()
                    .game(seedGame)
                    .value("pos_" + i)
                    .numericValue(values.get(i))
                    .owner(configName)
                    .order(i)
                    .build();
            configItemRepo.save(item);
        }
    }

    // ── Position seeding (grid layouts) ─────────────────────────────────

    /**
     * Stores grid positions with a layout name as owner.
     * To load at runtime:
     *   List<Position> layout = positionRepo.findByGameIdAndOwner(seedId, "ship_layout_1");
     */
    private void seedPositions(String layoutName, List<int[]> coords) {
        for (int[] coord : coords) {
            Position pos = Position.builder()
                    .game(seedGame)
                    .row(coord[0])
                    .col(coord[1])
                    .owner(layoutName)
                    .build();
            positionRepo.save(pos);
        }
    }

    // ── Random generators (use at runtime in setupGame()) ───────────────

    /**
     * Pick count random elements from a list. Returns a new shuffled sublist.
     */
    public static <T> List<T> randomSubset(List<T> source, int count) {
        List<T> copy = new ArrayList<>(source);
        Collections.shuffle(copy);
        return copy.subList(0, Math.min(count, copy.size()));
    }

    /**
     * Generate count random integers in [min, max].
     */
    public static List<Integer> randomValues(int count, int min, int max) {
        Random rng = new Random();
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            values.add(rng.nextInt(max - min + 1) + min);
        }
        return values;
    }

    /**
     * Generate count random non-overlapping grid positions within [0, gridSize).
     */
    public static List<int[]> randomPositions(int gridSize, int count) {
        List<int[]> all = new ArrayList<>();
        for (int r = 0; r < gridSize; r++) {
            for (int c = 0; c < gridSize; c++) {
                all.add(new int[]{r, c});
            }
        }
        Collections.shuffle(all);
        return all.subList(0, Math.min(count, all.size()));
    }

    /**
     * Pick a random letter from the alphabet (A-Z).
     */
    public static String randomLetter() {
        return String.valueOf((char) ('A' + new Random().nextInt(26)));
    }

    /**
     * Pick a random letter from a restricted set.
     */
    public static String randomLetterFrom(String letters) {
        return String.valueOf(letters.charAt(new Random().nextInt(letters.length())));
    }
}
