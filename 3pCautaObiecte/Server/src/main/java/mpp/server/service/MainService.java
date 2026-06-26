package mpp.server.service;

import mpp.model.*;
import mpp.repository.GameRepository;
import mpp.repository.GuessRepository;
import mpp.repository.PlayerConfigRepository;
import mpp.repository.PlayerRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);
    private static final int MAX_PLAYERS = 3;
    private static final int MAX_ROUNDS = 3;
    private static final String BLANK_BOARD = "_ _ _ _ _ _ _ _ _";

    private final EventService eventService;
    private final PlayerConfigRepository playerConfigRepository;
    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final GuessRepository guessRepository;

    public MainService(EventService eventService,
                       PlayerConfigRepository playerConfigRepository,
                       GameRepository gameRepository,
                       PlayerRepository playerRepository,
                       GuessRepository guessRepository) {
        this.eventService = eventService;
        this.playerConfigRepository = playerConfigRepository;
        this.gameRepository = gameRepository;
        this.playerRepository = playerRepository;
        this.guessRepository = guessRepository;
    }

    // ── 1. Join game (place 3 objects) ──────────────────────────────────

    public GameDto createPlayerConfig(PlayerConfig playerConfig) {
        // Find a waiting game or create a new one
        Game game = gameRepository.findAll().stream()
                .filter(g -> g.getGameStatus().equals(GameStatus.WAITING_FOR_PLAYERS))
                .findFirst().orElse(null);

        if (game == null) {
            game = new Game();
            game.setGameStatus(GameStatus.WAITING_FOR_PLAYERS);
            game.addPlayerConfig(playerConfig);
            gameRepository.save(game);
        } else {
            game.addPlayerConfig(playerConfig);
            gameRepository.update(game);
        }

        List<String> playerNames = game.getPlayerConfigs().stream()
                .map(pc -> pc.getPlayer().getUsername())
                .toList();

        GameDto dto = new GameDto(game.getId(), game.getGameStatus().toString(), playerNames);

        // Broadcast JOINED
        eventService.broadcast(new Event<>(EventType.JOINED, dto));

        // If 3 players → start the game
        if (game.getPlayerConfigs().size() == MAX_PLAYERS) {
            game.setGameStatus(GameStatus.STARTED);
            game.setCurrentRound(1);
            gameRepository.update(game);

            // Build blank boards for each player
            Map<String, String> boards = new LinkedHashMap<>();
            for (String name : playerNames) {
                boards.put(name, BLANK_BOARD);
            }

            GameStartDto startDto = new GameStartDto(
                    game.getId(), playerNames, boards, 1);
            eventService.broadcast(new Event<>(EventType.GAME_START, startDto));
        }

        return dto;
    }

    // ── 2. Submit a guess ───────────────────────────────────────────────

    public void submitGuess(GuessRequestDto req) {
        Game game = gameRepository.findById(req.gameId())
                .orElseThrow(() -> new IllegalArgumentException("Game not found"));

        if (game.getGameStatus() != GameStatus.STARTED) {
            throw new IllegalStateException("Game is not in progress");
        }

        Player guesser = playerRepository.findByUsername(req.guesserUsername())
                .orElseThrow(() -> new IllegalArgumentException("Guesser not found"));
        Player target = playerRepository.findByUsername(req.targetUsername())
                .orElseThrow(() -> new IllegalArgumentException("Target not found"));

        if (guesser.getUsername().equals(target.getUsername())) {
            throw new IllegalArgumentException("Cannot guess about yourself");
        }

        int round = game.getCurrentRound();

        // Check if this player already guessed this round
        List<Guess> roundGuesses = guessRepository.findByGameIdAndRound(game.getId(), round);
        boolean alreadyGuessed = roundGuesses.stream()
                .anyMatch(g -> g.getGuesser().getUsername().equals(guesser.getUsername()));
        if (alreadyGuessed) {
            throw new IllegalStateException("You already guessed this round");
        }

        // Find target's object positions
        Set<Integer> targetPositions = game.getPlayerConfigs().stream()
                .filter(pc -> pc.getPlayer().getUsername().equals(target.getUsername()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Target not in this game"))
                .getPositions();

        // Calculate points
        int points = calculatePoints(req.position(), targetPositions);

        // Determine mark
        String mark = determineMark(req.position(), targetPositions);

        // Save guess
        Guess guess = new Guess();
        guess.setGame(game);
        guess.setGuesser(guesser);
        guess.setTarget(target);
        guess.setPosition(req.position());
        guess.setRound(round);
        guess.setPoints(points);
        guessRepository.save(guess);

        // Check if all 3 players have guessed this round
        roundGuesses = guessRepository.findByGameIdAndRound(game.getId(), round);
        if (roundGuesses.size() == MAX_PLAYERS) {
            processRoundEnd(game, round, roundGuesses);
        }
    }

    // ── Scoring ─────────────────────────────────────────────────────────

    private int calculatePoints(int position, Set<Integer> objectPositions) {
        if (objectPositions.contains(position)) {
            return 7;
        }
        // Check adjacent (left and right)
        if (objectPositions.contains(position - 1) || objectPositions.contains(position + 1)) {
            return 3;
        }
        return 0;
    }

    private String determineMark(int position, Set<Integer> objectPositions) {
        if (objectPositions.contains(position)) return "O";
        if (objectPositions.contains(position - 1) || objectPositions.contains(position + 1)) return "N";
        return "C";
    }

    // ── Round end processing ────────────────────────────────────────────

    private void processRoundEnd(Game game, int round, List<Guess> roundGuesses) {
        // Build boards (accumulated across all rounds)
        List<Guess> allGuesses = guessRepository.findByGameId(game.getId());
        Map<String, String> boards = buildBoards(game, allGuesses);

        // Build guess results for this round
        List<RoundResultDto.GuessResultDto> guessResults = roundGuesses.stream()
                .map(g -> {
                    Set<Integer> targetPos = getTargetPositions(game, g.getTarget().getUsername());
                    String mark = determineMark(g.getPosition(), targetPos);
                    return new RoundResultDto.GuessResultDto(
                            g.getGuesser().getUsername(),
                            g.getTarget().getUsername(),
                            g.getPosition(),
                            mark,
                            g.getPoints());
                })
                .toList();

        boolean finished = round >= MAX_ROUNDS;

        List<ScoreDto> finalScores = null;
        if (finished) {
            game.setGameStatus(GameStatus.FINISHED);
            gameRepository.update(game);
            finalScores = computeFinalScores(game.getId());
        } else {
            // Advance to next round
            game.setCurrentRound(round + 1);
            gameRepository.update(game);
        }

        RoundResultDto resultDto = new RoundResultDto(
                game.getId(), round, boards, guessResults, finished, finalScores);

        if (finished) {
            eventService.broadcast(new Event<>(EventType.GAME_FINISHED, resultDto));
        } else {
            eventService.broadcast(new Event<>(EventType.ROUND_RESULT, resultDto));
        }
    }

    /**
     * Build the display boards for all players.
     * For each player, positions that were guessed about them are marked O/N/C.
     */
    private Map<String, String> buildBoards(Game game, List<Guess> allGuesses) {
        Map<String, String> boards = new LinkedHashMap<>();

        for (PlayerConfig pc : game.getPlayerConfigs()) {
            String username = pc.getPlayer().getUsername();
            Set<Integer> objectPositions = pc.getPositions();
            char[] board = new char[9];
            Arrays.fill(board, '_');

            // Find all guesses targeting this player
            for (Guess g : allGuesses) {
                if (g.getTarget().getUsername().equals(username)) {
                    int pos = g.getPosition();
                    if (pos >= 1 && pos <= 9) {
                        String mark = determineMark(pos, objectPositions);
                        board[pos - 1] = mark.charAt(0);
                    }
                }
            }

            // Format as "_ C _ _ O _ _ _ _"
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 9; i++) {
                if (i > 0) sb.append(' ');
                sb.append(board[i]);
            }
            boards.put(username, sb.toString());
        }

        return boards;
    }

    private Set<Integer> getTargetPositions(Game game, String targetUsername) {
        return game.getPlayerConfigs().stream()
                .filter(pc -> pc.getPlayer().getUsername().equals(targetUsername))
                .findFirst()
                .map(PlayerConfig::getPositions)
                .orElse(Set.of());
    }

    private List<ScoreDto> computeFinalScores(Long gameId) {
        List<Guess> allGuesses = guessRepository.findByGameId(gameId);
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Guess g : allGuesses) {
            scores.merge(g.getGuesser().getUsername(), g.getPoints(), Integer::sum);
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> new ScoreDto(e.getKey(), e.getValue()))
                .toList();
    }

    // ── Lookups ─────────────────────────────────────────────────────────

    public Optional<Player> findPlayerByUsername(String username) {
        return playerRepository.findByUsername(username);
    }

    /**
     * REST endpoint 3: players in a game + their initial positions.
     */
    public GamePlayersDto getGamePlayers(Long gameId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found"));

        List<GamePlayersDto.PlayerPositionsDto> players = game.getPlayerConfigs().stream()
                .map(pc -> new GamePlayersDto.PlayerPositionsDto(
                        pc.getPlayer().getUsername(), pc.getPositions()))
                .toList();

        return new GamePlayersDto(game.getId(), game.getGameStatus().toString(), players);
    }

    /**
     * REST endpoint 4: a player's guesses in a game + points per round.
     */
    public PlayerGuessesDto getPlayerGuesses(Long gameId, String username) {
        List<Guess> guesses = guessRepository.findByGameIdAndGuesserUsername(gameId, username);

        List<PlayerGuessesDto.GuessDetail> details = guesses.stream()
                .map(g -> new PlayerGuessesDto.GuessDetail(
                        g.getRound(),
                        g.getTarget().getUsername(),
                        g.getPosition(),
                        g.getPoints()))
                .toList();

        return new PlayerGuessesDto(username, gameId, details);
    }
}
