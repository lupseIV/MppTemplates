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

    private final GameRepository gameSessionRepo;
    private final EventService eventService;

    public MainService(GameRepository gameSessionRepo, EventService eventService) {
        this.gameSessionRepo = gameSessionRepo;
        this.eventService = eventService;
    }

    // TODO: inject repos, add business methods
    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());


    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }

    public Optional<Game> getCurrentSession() {
        return gameSessionRepo.findTopByOrderByIdDesc();
    }

    @Transactional
    public Game initializeGame(String startingUser){

        // Verificăm dacă un joc nu este deja în desfășurare
        Optional<Game> currentGame = gameSessionRepo.findTopByOrderByIdDesc();
        if (currentGame.isPresent() && currentGame.get().getStatus() == Game.GameStatus.PLAYING) {
            throw new IllegalStateException("Un joc este deja în desfășurare!");
        }

        if (activeWebsocketUsers.isEmpty()) {
            activeWebsocketUsers.add(startingUser);
        }

        Game session = new Game();
        session.setStatus(Game.GameStatus.PLAYING);

        List<PlayerState> participantStates = new ArrayList<>();
        List<String> playerList = new ArrayList<>(activeWebsocketUsers);

        for (String username : playerList) {
            List<String> randomCards = generate4RandomCards(); // Ex: ["6", "A", "K", "7"]
            PlayerState state = new PlayerState(username, randomCards);
            participantStates.add(state);
        }

        // Salvăm cărțile ÎNAINTE de persist (evităm orice problemă Hibernate la re-citire)
        Map<String, List<String>> playerCardsMap = new HashMap<>();
        for (PlayerState state : participantStates) {
            playerCardsMap.put(state.getUsername(), new ArrayList<>(state.getCards()));
        }

        session.setActivePlayers(participantStates);
        Game savedSession = gameSessionRepo.save(session);

        // Un singur broadcast cu toate cărțile — fiecare client își extrage propriile
        GameStartEvent payload = new GameStartEvent(playerList, playerCardsMap);
        eventService.broadcast(new Event<>(EventType.GAME_START, payload));

        return savedSession;
    }


    @Transactional
    public void playCard(String username, String card) {
        Game session = gameSessionRepo.findTopByOrderByIdDesc()
                .orElseThrow(() -> new ResourceNotFoundException("Nu există un joc activ"));

        // 1. Găsim starea jucătorului curent în sesiune
        PlayerState playerState = session.getActivePlayers().stream()
                .filter(p -> p.getUsername().equalsIgnoreCase(username))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Jucătorul nu face parte din acest joc"));

        // Validare: nu poate alege altă carte dacă a ales deja în această rundă
        if (playerState.getChosenCard() != null) {
            throw new IllegalStateException("Ai ales deja o carte pentru această rundă!");
        }

        // Validare: cartea trebuie să fie în lista de cărți disponibile
        if (!playerState.getCards().contains(card)) {
            throw new IllegalArgumentException("Cartea '" + card + "' nu se află în pachetul tău!");
        }

        // Înregistrăm alegerea
        playerState.setChosenCard(card);
        gameSessionRepo.save(session);

        // 2. Verificăm dacă TOȚI jucătorii activi au ales o carte
        boolean allChosen = session.getActivePlayers().stream()
                .allMatch(p -> p.getChosenCard() != null);

        if (allChosen) {
            evaluateRound(session);
        }
    }

    private void evaluateRound(Game session) {
        Map<String, String> roundChoices = new HashMap<>();
        String roundWinner = "DRAW";
        int highestValue = -1;
        boolean hasDuplicateMax = false;

        // Mapare pentru puterile cărților ca să le putem compara ușor
        Map<String, Integer> cardValues = Map.of(
                "6",6, "7",7, "8",8, "9",9, "J",11, "Q",12, "K",13, "A",14);

        // 1. Colectăm alegerile și determinăm cartea maximă
        for (PlayerState p : session.getActivePlayers()) {
            roundChoices.put(p.getUsername(), p.getChosenCard());
            int currentCardValue = cardValues.getOrDefault(p.getChosenCard(), 0);

            if (currentCardValue > highestValue) {
                highestValue = currentCardValue;
                roundWinner = p.getUsername();
                hasDuplicateMax = false;
            } else if (currentCardValue == highestValue) {
                hasDuplicateMax = true;
            }
        }

        // Dacă doi sau mai mulți au ales aceeași carte maximă, nu câștigă niciunul
        if (hasDuplicateMax) {
            roundWinner = "DRAW";
        }

        // 2. Calculăm cărțile câștigate în această rundă
        List<String> wonCardsThisRound = new ArrayList<>();
        if (!roundWinner.equals("DRAW")) {
            final String winnerName = roundWinner;
            // Câștigătorul primește cărțile celorlalți participanți
            for (PlayerState p : session.getActivePlayers()) {
                if (!p.getUsername().equals(winnerName)) {
                    wonCardsThisRound.add(p.getChosenCard());
                }
            }
            PlayerState winnerState = session.getActivePlayers().stream()
                    .filter(p -> p.getUsername().equals(winnerName))
                    .findFirst().get();
            winnerState.setScore(winnerState.getScore() + wonCardsThisRound.size());
        }

        // 3. Persistăm runda în istoricul jocului
        int roundNumber = session.getRounds().size() + 1;
        Round round = new Round(roundNumber, new HashMap<>(roundChoices), roundWinner, wonCardsThisRound);
        session.getRounds().add(round);

        // 4. Eliminăm cărțile jucate din pachetul fiecăruia și resetăm selecția de rundă
        Map<String, Integer> updatedScores = new HashMap<>();
        for (PlayerState p : session.getActivePlayers()) {
            String playedCard = p.getChosenCard();
            List<String> mutableCards = new ArrayList<>(p.getCards());
            mutableCards.remove(playedCard);
            p.setCards(mutableCards);
            p.setChosenCard(null);
            updatedScores.put(p.getUsername(), p.getScore());
        }

        // 5. Verificăm dacă s-au terminat cărțile
        boolean isGameOver = session.getActivePlayers().stream()
                .allMatch(p -> p.getCards().isEmpty());
        String finalWinner = null;
        if (isGameOver) {
            session.setStatus(Game.GameStatus.FINISHED);
            int maxScore = updatedScores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            List<String> topPlayers = updatedScores.entrySet().stream()
                    .filter(e -> e.getValue() == maxScore)
                    .map(Map.Entry::getKey)
                    .toList();
            finalWinner = topPlayers.size() == 1 ? topPlayers.get(0) : String.join(", ", topPlayers);
            session.setWinner(finalWinner);
        }

        gameSessionRepo.save(session);

        // 6. Trimitem rezultatul rundei prin WebSocket către toată lumea
        RoundResultEvent eventPayload = new RoundResultEvent(roundChoices, roundWinner, updatedScores, isGameOver, finalWinner);
        eventService.broadcast(new Event<>(EventType.ROUND_COMPLETE, eventPayload));
    }

    @Transactional
    public void resetGame() {
        Game session = new Game();
        session.setStatus(Game.GameStatus.NOT_STARTED);
        gameSessionRepo.save(session);

        eventService.broadcast(new Event<>(EventType.UPDATED, null));
    }

    private List<String> generate4RandomCards() {
        List<String> deck = Arrays.asList("6", "7", "8", "9", "J", "Q", "K", "A");
        Collections.shuffle(deck);
        return new ArrayList<>(deck.subList(0, 4)); // Extrage exact 4 cărți
    }
}
