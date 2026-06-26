package mpp.server.service;

import jakarta.transaction.Transactional;
import mpp.model.Game;
import mpp.model.PlayerState;
import mpp.model.Round;
import mpp.repository.GameRepository;
import mpp.server.exception.ResourceNotFoundException;
import mpp.server.service.dto.Event;
import mpp.server.service.dto.EventType;
import mpp.server.service.dto.GameStartEvent;
import mpp.server.service.dto.RoundResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final EventService eventService;
    private final GameRepository gameRepo;

    public MainService(EventService eventService, GameRepository gameRepository) {
        this.eventService = eventService;
        this.gameRepo = gameRepository;
    }

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    // Lista de cuvinte pe care serverul le alege ca tinta
    private static final List<String> WORD_POOL = new ArrayList<>(Arrays.asList(
            "PORT", "TRON", "GROT", "TRIO", "PION",
            "ROTI", "GORI", "PONT", "TROG", "PRIG",
            "GROP", "TORN", "GRIT", "NOIR", "IRON"
    ));

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    public Optional<Game> getCurrentSession() {
        return gameRepo.findTopByOrderByIdDesc();
    }

    @Transactional
    public Game initializeGame(String startingUser) {

        Optional<Game> currentGame = gameRepo.findTopByOrderByIdDesc();
        if (currentGame.isPresent() && currentGame.get().getStatus() == Game.GameStatus.PLAYING) {
            throw new IllegalStateException("Un joc este deja in desfasurare!");
        }

        if (activeWebsocketUsers.isEmpty()) {
            activeWebsocketUsers.add(startingUser);
        }

        Game session = new Game();
        session.setStatus(Game.GameStatus.PLAYING);
        session.setRoundNumber(1);
        session.setMaxRounds(3);

        // Alegem cuvantul tinta pentru prima runda
        String targetWord = pickRandomWord();
        session.setTargetWord(targetWord);

        // Amestecam literele cuvantului tinta
        List<String> shuffledLetters = shuffleWord(targetWord);

        List<PlayerState> participantStates = new ArrayList<>();
        List<String> playerList = new ArrayList<>(activeWebsocketUsers);

        for (String username : playerList) {
            // Toti jucatorii primesc ACELEASI litere (amestecate)
            PlayerState state = new PlayerState(username, new ArrayList<>(shuffledLetters));
            participantStates.add(state);
        }

        // Salvam literele INAINTE de persist
        Map<String, List<String>> playerLettersMap = new HashMap<>();
        for (PlayerState state : participantStates) {
            playerLettersMap.put(state.getUsername(), new ArrayList<>(state.getLetters()));
        }

        session.setActivePlayers(participantStates);
        Game savedSession = gameRepo.save(session);

        // Broadcast cu literele - fiecare client isi extrage propriile
        GameStartEvent payload = new GameStartEvent(playerList, playerLettersMap);
        eventService.broadcast(new Event<>(EventType.GAME_START, payload));

        return savedSession;
    }

    @Transactional
    public void playWord(String username, String word) {
        Game session = gameRepo.findTopByOrderByIdDesc()
                .orElseThrow(() -> new ResourceNotFoundException("Nu exista un joc activ"));

        if (session.getStatus() != Game.GameStatus.PLAYING) {
            throw new IllegalStateException("Jocul nu este in desfasurare!");
        }

        PlayerState playerState = session.getActivePlayers().stream()
                .filter(p -> p.getUsername().equalsIgnoreCase(username))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Jucatorul nu face parte din acest joc"));

        if (playerState.getChosenWord() != null) {
            throw new IllegalStateException("Ai ales deja un cuvant pentru aceasta runda!");
        }

        // Validare: cuvantul trebuie sa fie format din exact literele primite
        if (!isValidAnagram(word.toUpperCase(), playerState.getLetters())) {
            throw new IllegalArgumentException("Cuvantul trebuie sa contina exact literele primite!");
        }

        playerState.setChosenWord(word.toUpperCase());
        gameRepo.save(session);

        // Verificam daca TOTI jucatorii au ales un cuvant
        boolean allChosen = session.getActivePlayers().stream()
                .allMatch(p -> p.getChosenWord() != null);

        if (allChosen) {
            evaluateRound(session);
        }
    }

    private void evaluateRound(Game session) {
        String targetWord = session.getTargetWord();
        Map<String, String> roundChoices = new HashMap<>();
        Map<String, Integer> roundScores = new HashMap<>();
        Map<String, Integer> updatedTotalScores = new HashMap<>();

        // 1. Calculam punctele pentru fiecare jucator
        for (PlayerState p : session.getActivePlayers()) {
            String guess = p.getChosenWord();
            roundChoices.put(p.getUsername(), guess);

            int points = calculateScore(targetWord, guess);
            roundScores.put(p.getUsername(), points);

            // Actualizam scorul total
            p.setScore(p.getScore() + points);
            updatedTotalScores.put(p.getUsername(), p.getScore());
        }

        // 2. Persistam runda in istoricul jocului
        int currentRound = session.getRoundNumber();
        Round round = new Round(currentRound, targetWord, new HashMap<>(roundChoices), new HashMap<>(roundScores));
        session.getRounds().add(round);

        // 3. Verificam daca s-au terminat rundele
        boolean isGameOver = currentRound >= session.getMaxRounds();
        String finalWinner = null;

        if (isGameOver) {
            session.setStatus(Game.GameStatus.FINISHED);
            int maxScore = updatedTotalScores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            List<String> topPlayers = updatedTotalScores.entrySet().stream()
                    .filter(e -> e.getValue() == maxScore)
                    .map(Map.Entry::getKey)
                    .toList();
            finalWinner = topPlayers.size() == 1 ? topPlayers.get(0) : String.join(", ", topPlayers);
            session.setWinner(finalWinner);
        } else {
            // Pregatim runda urmatoare
            session.setRoundNumber(currentRound + 1);
            String newTargetWord = pickRandomWord();
            session.setTargetWord(newTargetWord);
            List<String> newShuffledLetters = shuffleWord(newTargetWord);

            // Resetam starea jucatorilor pentru runda noua
            for (PlayerState p : session.getActivePlayers()) {
                p.setChosenWord(null);
                p.setLetters(new ArrayList<>(newShuffledLetters));
                p.setInitialLetters(new ArrayList<>(newShuffledLetters));
            }
        }

        gameRepo.save(session);

        // 4. Broadcast rezultatul rundei
        Map<String, List<String>> newLettersMap = null;
        if (!isGameOver) {
            newLettersMap = new HashMap<>();
            for (PlayerState p : session.getActivePlayers()) {
                newLettersMap.put(p.getUsername(), new ArrayList<>(p.getLetters()));
            }
        }

        RoundResultEvent eventPayload = new RoundResultEvent(
                roundChoices, targetWord, roundScores, updatedTotalScores,
                currentRound, isGameOver, finalWinner, newLettersMap
        );
        eventService.broadcast(new Event<>(EventType.ROUND_COMPLETE, eventPayload));
    }

    /**
     * Calculeaza punctele: numarul de litere ghicite corect (pe pozitia corecta)
     */
    private int calculateScore(String targetWord, String guess) {
        int score = 0;
        int len = Math.min(targetWord.length(), guess.length());
        for (int i = 0; i < len; i++) {
            if (targetWord.charAt(i) == guess.charAt(i)) {
                score++;
            }
        }
        return score;
    }

    /**
     * Verifica daca cuvantul este o anagrama valida a literelor primite
     */
    private boolean isValidAnagram(String word, List<String> availableLetters) {
        if (word.length() != availableLetters.size()) return false;

        List<String> lettersCopy = new ArrayList<>(availableLetters);
        for (char c : word.toCharArray()) {
            String letter = String.valueOf(c).toUpperCase();
            if (!lettersCopy.remove(letter)) {
                return false;
            }
        }
        return lettersCopy.isEmpty();
    }

    @Transactional
    public List<Game> getAllGames() {
        return gameRepo.findAll();
    }

    @Transactional
    public void resetGame() {
        Game session = new Game();
        session.setStatus(Game.GameStatus.NOT_STARTED);
        gameRepo.save(session);

        eventService.broadcast(new Event<>(EventType.UPDATED, null));
    }

    private String pickRandomWord() {
        Random rand = new Random();
        return WORD_POOL.get(rand.nextInt(WORD_POOL.size()));
    }

    private List<String> shuffleWord(String word) {
        List<String> letters = new ArrayList<>();
        for (char c : word.toCharArray()) {
            letters.add(String.valueOf(c));
        }
        Collections.shuffle(letters);
        return letters;
    }
}
