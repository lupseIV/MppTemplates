package mpp.server.service;

import jakarta.transaction.Transactional;
import mpp.model.*;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.server.service.dto.*;
import org.apache.coyote.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Main business logic service — implement per exam subject.
 *
 * Inject your repositories here and add methods for your domain operations.
 * Use EventService to broadcast updates after mutations.
 *
 * Example:
 *   @Service
 *   public class MainService {
 *       private final ParticipantRepo participantRepo;
 *       private final EventService eventService;
 *
 *       public MainService(ParticipantRepo participantRepo, EventService eventService) {
 *           this.participantRepo = participantRepo;
 *           this.eventService = eventService;
 *       }
 *
 *       public ParticipantDto addParticipant(CreateParticipantDto dto) {
 *           Participant p = new Participant();
 *           p.setName(dto.name());
 *           participantRepo.save(p);
 *           ParticipantDto result = ParticipantDto.fromEntity(p);
 *           eventService.broadcast(new Event<>(EventType.CREATED, result));
 *           return result;
 *       }
 *   }
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final EventService eventService;
    private final GameRepository gameRepo;
    private final PlayerRepository playerRepo;
    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());
    private String lastTurn;

    public MainService(EventService eventService, GameRepository gameRepo, PlayerRepository playerRepo) {
        this.eventService = eventService;
        this.gameRepo = gameRepo;
        this.playerRepo = playerRepo;
    }
    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    public Optional<Game> getCurrentSession(){
        return gameRepo.findTopByOrderByIdDesc();
    }

    @Transactional
    public Game initializeGame(String startingUser) {

        Optional<Game> currentGame = gameRepo.findTopByOrderByIdDesc();
        if (currentGame.isPresent() && currentGame.get().getStatus() == GameStatus.PLAYING) {
            throw new IllegalStateException("Un joc este deja in desfasurare!");
        }

        if (activeWebsocketUsers.size() < 2) {
            throw new IllegalStateException("Un joc trebuie sa aiba cel putin 2 jucatori!");
        }

        Game session = new Game();
        session.setStatus(GameStatus.PLAYING);

        List<Player> sessionPlayers = new ArrayList<>();
        activeWebsocketUsers.forEach(username -> {
            playerRepo.findByUsername(username).ifPresent(sessionPlayers::add);
        });

        session.setPlayers(sessionPlayers);
        session.addRound();
        Game savedSession = gameRepo.save(session);

        GameStartEvent payload = new GameStartEvent(sessionPlayers.stream().map(Player::getUsername).toList(), null);
        eventService.broadcast(new Event<>(EventType.GAME_START, payload));

        return savedSession;
    }

    @Transactional
    public Game registerWordForUser(String username, String word) {
        Optional<Game> currentGame = gameRepo.findTopByOrderByIdDesc();
        if (currentGame.isEmpty() || currentGame.get().getStatus() != GameStatus.PLAYING) {
            throw new IllegalStateException("Nu exista un joc activ!");
        }

        if (currentGame.get().getConfigItems().size() == currentGame.get().getPlayers().size()) {
            throw new IllegalStateException("Toate cuvintele au fost deja inregistrate!");
        }

        Game game = currentGame.get();
        Player player = playerRepo.findByUsername(username)
                .orElseThrow(() -> new HttpClientErrorException(org.springframework.http.HttpStatus.NOT_FOUND, "Jucatorul nu a fost gasit!"));

        if (!game.getPlayers().contains(player)) {
            throw new IllegalArgumentException("Jucatorul nu este in joc!");
        }

        if (game.getConfigItems().stream().anyMatch(item -> item.getOwner().equals(username))) {
            throw new IllegalStateException("Jucatorul a inregistrat deja un cuvant!");
        }

        if ( word.length() != 3){
            throw new IllegalStateException("Cuvantul trebuie sa aiba exact 3 litere!");
        }

        ConfigItem userWord = new ConfigItem(game,  word.toLowerCase(), username);
        game.getConfigItems().add(userWord);

        gameRepo.save(game);
        log.info("Cuvant inregistrat la joc {}!", game.getConfigItems().stream().map(ConfigItem::getValue).toList());
        if(game.getConfigItems().size() == game.getPlayers().size()){
            Map<String,String> playerWords = new HashMap<>();
            game.getConfigItems().forEach(item -> playerWords.put(item.getOwner(), encodeWord(game, item.getValue(),null)));
            log.info("Cuvant inregistrat la joc {}!", playerWords);

            GameStartEvent payload = new GameStartEvent(
                    game.getPlayers().stream().map(Player::getUsername).toList(),
                    playerWords);
            this.lastTurn = activeWebsocketUsers.stream().toList().getFirst();
            eventService.broadcast(new Event<>(EventType.GAME_WORDS_REGISTERED, payload));
            eventService.broadcast(new Event<>(EventType.NEXT_TURN_EVENT, new NextTurnEvent(this.lastTurn)));
        }

        return game;
    }

    @Transactional
    public Choice registerGuess(String username, String guessingFor, String letter){
        if (!username.equals(this.lastTurn)){
            throw new IllegalStateException("Nu este randul tau!");
        }


        Optional<Game> currentGame = gameRepo.findTopByOrderByIdDesc();
        if (currentGame.isEmpty() || currentGame.get().getStatus() != GameStatus.PLAYING) {
            throw new IllegalStateException("Nu exista un joc activ!");
        }
        Game game = currentGame.get();
        Player player = playerRepo.findByUsername(username)
                .orElseThrow(() -> new HttpClientErrorException(org.springframework.http.HttpStatus.NOT_FOUND, "Jucatorul nu a fost gasit!"));

        if (!game.getPlayers().contains(player)) {
            throw new IllegalArgumentException("Jucatorul nu este in joc!");
        }

        Player guessingForPlayer = playerRepo.findByUsername(guessingFor)
                .orElseThrow(() -> new HttpClientErrorException(org.springframework.http.HttpStatus.NOT_FOUND, "Jucatorul nu a fost gasit!"));

        if (!game.getPlayers().contains(guessingForPlayer)) {
            throw new IllegalArgumentException("Jucatorul nu este in joc!");
        }

        if (username.equals(guessingFor)) {
            throw new IllegalStateException("Nu poti ghici propriul cuvant!");
        }

        if (letter.isBlank()){
            throw new IllegalStateException("Trebuie sa fie o litera");
        }

        boolean alreadyGuessed = game.getChoices().stream()
                .filter(c -> "exists".equals(c.getResult()))
                .filter(c -> guessingFor.equals(c.getExtraValue()))
                .anyMatch(c -> letter.toLowerCase().equals(c.getValue()));
        if (alreadyGuessed) {
            throw new IllegalStateException("Litera a fost deja ghicita pentru acest cuvant!");
        }

        var activeRound = game.getRounds().getLast();

        Choice guess = Choice.builder()
                .game(game)
                .round(activeRound) // <--- CRITICAL FIX: Link the choice back to the active round!
                .player(player)
                .value(letter.toLowerCase())
                .extraValue(guessingFor)
                .build();

        ConfigItem guessWord = game.getConfigItems().stream()
                .filter(item -> item.getOwner().equals(guessingFor))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Jucatorul nu a inregistrat un cuvant!"));

        log.info("Guess word {}", guessWord.getValue());
        if(guessWord.getValue().contains(letter.toLowerCase())){
            guess.setResult("exists");
            guess.setPoints(1);
        } else {
            guess.setResult("non-exists");
        }

// Add bidirectional updates before cascading saves
        activeRound.getChoices().add(guess);
        game.getChoices().add(guess);
        gameRepo.save(game);

        log.info("Jucatorul {} a ghicit litera {} pentru jucatorul {}. Rezultat: {}", username, letter, guessingFor, guess.getResult());

        if(guess.getResult().equals("exists")){
            CorrectGuessEvent payload = new CorrectGuessEvent(
                    guessingFor, encodeWord(game, guessWord.getValue(), guessingFor),
                    username, computeScores(game));
            log.info("Broadcasting correct guess event for player {}: {}", guessingFor, payload);
            eventService.broadcast(new Event<>(EventType.GAME_CORRECT_GUESS, payload));

            if (checkGameOver(game)) {
                return guess;
            }
        }

        log.info("Numarl de ghiciri in runda {}: {} / {}",
                activeRound.getRoundNumber(),
                activeRound.getChoices().size(),
                game.getPlayers().size());
        List<String> gamePlayers = game.getPlayers().stream()
                .map(Player::getUsername)
                .toList();

        int currentTurnIndex = gamePlayers.indexOf(this.lastTurn);

        int nextTurnIndex = (currentTurnIndex + 1) % gamePlayers.size();
        this.lastTurn = gamePlayers.get(nextTurnIndex);

        if (activeRound.getChoices().size() == game.getPlayers().size()) {
            activeRound.setCompleted(true);
            game.addRound();
            gameRepo.save(game);

            this.lastTurn = gamePlayers.getFirst();

            log.info("Runda s-a incheiat. Se trimite NEW_ROUND_EVENT.");
            eventService.broadcast(new Event<>(EventType.NEW_ROUND_EVENT, null));
        }

        log.info("Broadcasting next turn event for player {}", this.lastTurn);
        eventService.broadcast(new Event<>(EventType.NEXT_TURN_EVENT, new NextTurnEvent(this.lastTurn)));
        return guess;
    }

    @Transactional
    public PlayerStats getPlayerStatsForGame(Long gameId, Long playerId) throws BadRequestException {
        Game currentGame = gameRepo.findById(gameId)
                .orElseThrow(() -> new BadRequestException("Nu exista un joc cu id-ul " + gameId));

        Player player = playerRepo.findById(playerId)
                .orElseThrow(() -> new BadRequestException("Nu exista un jucator cu id-ul " + playerId));

        List<String> concatenatedChoices = currentGame.getChoicesFor(player.getUsername()).stream()
                .map(Choice::getValue)
                .toList();

        Integer score = currentGame.getChoices().stream()
                .filter(choice -> choice.getPlayer().getId().equals(playerId))
                .filter(choice -> choice.getResult().equals("exists"))
                .mapToInt(choice -> 1)
                .sum();

        return new PlayerStats(concatenatedChoices, score);
    }

    /**
     * Verifică dacă toate literele din toate cuvintele au fost ghicite.
     * Dacă da, setează jocul pe FINISHED, determină câștigătorul și broadcast GAME_OVER.
     */
    private boolean checkGameOver(Game game) {
        boolean allGuessed = true;

        for (ConfigItem item : game.getConfigItems()) {
            String word = item.getValue().toLowerCase();
            String owner = item.getOwner();

            Set<String> guessedLetters = game.getChoices().stream()
                    .filter(c -> "exists".equals(c.getResult()))
                    .filter(c -> owner.equals(c.getExtraValue()))
                    .map(c -> c.getValue().toLowerCase())
                    .collect(Collectors.toSet());

            for (char ch : word.toCharArray()) {
                if (Character.isLetter(ch) && !guessedLetters.contains(String.valueOf(ch))) {
                    allGuessed = false;
                    break;
                }
            }
            if (!allGuessed) break;
        }

        if (allGuessed) {
            game.setStatus(GameStatus.FINISHED);
            gameRepo.save(game);

            Map<String, Integer> scores = computeScores(game);
            String winner = scores.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("");

            log.info("Jocul s-a terminat! Castigator: {} | Scoruri: {}", winner, scores);
            eventService.broadcast(new Event<>(EventType.GAME_OVER, new GameOverEvent(winner, scores)));
        }

        return allGuessed;
    }

    /**
     * Calculează scorurile tuturor jucătorilor din joc (câte litere corecte a ghicit fiecare).
     */
    private Map<String, Integer> computeScores(Game game) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Player p : game.getPlayers()) {
            scores.put(p.getUsername(), 0);
        }
        game.getChoices().stream()
                .filter(c -> "exists".equals(c.getResult()))
                .forEach(c -> scores.merge(c.getPlayer().getUsername(), 1, Integer::sum));
        return scores;
    }

    private String encodeWord(Game game, String word, String wordOwner) {
        if (word == null || word.isEmpty()) {
            return "";
        }

        Set<String> guessedLetters = getCurrentSession()
                .orElseThrow(() -> new IllegalStateException("Nu există o sesiune activă!"))
                .getChoices().stream()
                .filter(choice -> "exists".equals(choice.getResult())) //
                .filter(choice -> wordOwner.equals(choice.getExtraValue())) // ghicit pentru acest jucător
                .map(choice -> choice.getValue().toLowerCase()) //
                .collect(Collectors.toSet());

        StringBuilder result = new StringBuilder();
        String lowerWord = word.toLowerCase();

        for (int i = 0; i < lowerWord.length(); i++) {
            char ch = lowerWord.charAt(i);

            if (!Character.isLetter(ch)) {
                result.append(ch); // Păstrăm spații sau cratime dacă există
                continue;
            }

            String currentCharStr = String.valueOf(ch);
            if (guessedLetters.contains(currentCharStr)) {
                result.append(currentCharStr.toLowerCase());
            }
            else {
                if (ch == 'a' || ch == 'e' || ch == 'i' || ch == 'o' || ch == 'u') {
                    result.append('V');
                } else {
                    result.append('C');
                }
            }
        }
        return result.toString();
    }
}
