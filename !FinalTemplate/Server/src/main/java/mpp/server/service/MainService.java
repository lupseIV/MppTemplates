package mpp.server.service;

import mpp.model.*;
import mpp.repository.ConfigItemRepository;
import mpp.repository.GameRepository;
import mpp.repository.PlayerRepository;
import mpp.repository.RoundRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    @Value("${game.requiredPlayers:3}")
    private int REQUIRED_PLAYERS;

    private final EventService eventService;
    private final ConfigInitializer configInitializer;
    private final GameLogic gameLogic;

    private final RoundRepository roundRepository;
    private final GameRepository gameRepository;
    private final ConfigItemRepository configItemRepository;
    private final PlayerRepository playerRepository;

    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public MainService(EventService eventService, ConfigInitializer configInitializer, GameLogic gameLogic,
                       RoundRepository roundRepository, GameRepository gameRepository,
                       ConfigItemRepository configItemRepository, PlayerRepository playerRepository) {
        this.eventService = eventService;
        this.configInitializer = configInitializer;
        this.gameLogic = gameLogic;
        this.roundRepository = roundRepository;
        this.gameRepository = gameRepository;
        this.configItemRepository = configItemRepository;
        this.playerRepository = playerRepository;
    }

    public void registerUserActive(String username) {
        log.info("[USER ACTIVE] Registering user '{}' as active", username);
        // Additional logic to track active users can be implemented here
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username){
        log.info("[USER ACTIVE] Removing user '{}' as active", username);
        activeWebsocketUsers.remove(username);
    }

    @Transactional
    public Game joinLobby(String nickname, int age) {
        log.info("[SERVICE ENTRY] joinLobby called for user={} age={}", nickname, age);

        // Find or create player
        // ═════════════════════════════════════════════════════════════════════════
        // 🛡️ STEP 1: CHECK RECONNECT PRE-EMPTIVELY (BEFORE WRITING DIRTY STATES)
        // ═════════════════════════════════════════════════════════════════════════
        List<Game> activeGames = gameRepository.findByIsFinishedFalse();

        for (Game activeGame : activeGames) {
            boolean alreadyInGame = activeGame.getPlayers().stream()
                    .anyMatch(p -> p.getUsername().equals(nickname));

            if (alreadyInGame) {
                log.info("[RECONNECT] Player {} is already part of active Game ID {}. Returning existing context.",
                        nickname, activeGame.getId());
                return activeGame; // Pure read early exit. No hidden update collision crashes.
            }
        }

        // ═════════════════════════════════════════════════════════════════════════
        // 🚪 STEP 2: FRESH ENTRY -> MUTATIONS HAPPEN ONLY IF NOT RECONNECTING
        // ═════════════════════════════════════════════════════════════════════════
        Player player = playerRepository.findByUsername(nickname)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        // Update their age if it changed
        player.setAge(age);
        playerRepository.save(player);

        Optional<Game> openLobby = activeGames.stream()
                .filter(g -> g.getPlayers().size() < REQUIRED_PLAYERS)
                .findFirst();

        Game game;
        if (openLobby.isPresent()) {
            game = openLobby.get();
            game.getPlayers().add(player);
            game = gameRepository.save(game);
        } else {
            game = new Game();
            game.setFinished(false);
            game.setTotalRounds(REQUIRED_PLAYERS);
            game.setPlayers(new java.util.ArrayList<>(List.of(player)));
            game = gameRepository.save(game);
        }

        // Check if room is full
        if (game.getPlayers().size() == REQUIRED_PLAYERS) {
            log.info("[LOBBY FULL] Game ID {} is filled. Initializing configurations.", game.getId());
            // Generate rules choices using the isolated initialization rule strategy
            List<ConfigItem> choices = configInitializer.generateConfigChoices(REQUIRED_PLAYERS);

            //TODO : logica de ordine a jucatorilor
            // Elect the first player using age criteria (e.g., youngest goes first)
            List<Player> sortedByAgeAsc = game.getPlayers().stream()
                    .sorted(Comparator.comparingInt(Player::getAge))
                    .toList();

            // First player:
            String startingPlayer = sortedByAgeAsc.getFirst().getUsername();

            // Broadcast to all active sockets
            eventService.broadcast(new Event<>(EventType.ALL_PLAYERS_JOINED,
                    new AllPlayersJoinedDto(game.getId(), List.of(configItemRepository.findById(1L).get()), startingPlayer)));
        }

        return game;
    }


    /**
     * Endpoint to save the chosen game configuration setup before turn loops begin.
     */
    @Transactional
    public void selectGameConfiguration(Long gameId, String selectedConfigValue) {
        log.info("[CONFIG] Applying config value '{}' to game ID {}", selectedConfigValue, gameId);

        Game game = gameRepository.findById(gameId).orElseThrow(() -> new RuntimeException("Game not found"));
        ConfigItem pickedConfig = configItemRepository.findByCategoryOrType(selectedConfigValue)
                .orElseThrow(() ->
                        new RuntimeException("Configuration rule template variant not found: " + selectedConfigValue));

        game.setActiveConfigValue(selectedConfigValue);
        gameRepository.save(game);

        // Notify clients configuration phase has successfully wrapped up
        AllConfigsPicked payloadDto = new AllConfigsPicked(List.of(pickedConfig));
        eventService.broadcast(new Event<>(EventType.ALL_CONFIGS_PICKED, payloadDto));
    }

    @Transactional
    public void submitPlayerMove(Long gameId, Long playerId, String movePayload, int currentRoundNum) {
        log.info("[MOVE] Player ID {} submitted '{}' for Round {}", playerId, movePayload, currentRoundNum);
        Game game = gameRepository.findById(gameId).orElseThrow();
        Player player = playerRepository.findById(playerId).orElseThrow();

        // 1. Persist turn movement to database
        Round round = new Round();
        round.setGame(game);
        round.setPlayer(player);
        round.setRoundNumber(currentRoundNum);
        round.setPlayerSubmission(movePayload);
        roundRepository.save(round);

        // 2. Fetch all peer actions for this iteration step
        List<Round> activeSubmissions = roundRepository.findByGameIdAndRoundNumber(gameId, currentRoundNum);

        // 3. Evaluate if all room participants have checked in
        if (activeSubmissions.size() == game.getPlayers().size()) {
            log.info("[ROUND EVALUATE] Processing scores for round {}", currentRoundNum);

            // Loop and evaluate through abstract strategy logic engine
            for (Round r : activeSubmissions) {
                int points = gameLogic.calculateScore(r.getPlayerSubmission(), game.getActiveConfigValue());
                r.setPointsEarned(points);
                roundRepository.save(r);
            }

            // Correctly map the aggregated scores to your RoundEndDto record structure
            List<PlayerScoreSnapshot> snapshots = activeSubmissions.stream()
                    .map(r -> new PlayerScoreSnapshot(
                            r.getPlayer().getUsername(),
                            r.getPlayerSubmission(),
                            r.getPointsEarned()))
                    .toList();

            RoundEndDto roundEndDto = new RoundEndDto(currentRoundNum, game.getActiveConfigValue(), snapshots);

            // Check if final round index limits are reached
            if (currentRoundNum >= game.getTotalRounds()) {
                game.setFinished(true);
                gameRepository.save(game);

                // Pull aggregated scoreboard matrix from custom native query
                List<Object[]> scoringTable = roundRepository.getLeaderboardForGame(gameId);

                String absoluteWinner = scoringTable.isEmpty() ?
                        "N/A" : (String) scoringTable.getFirst()[0];

                Integer winnerPoints = scoringTable.isEmpty() ?
                        0 : ((Long) scoringTable.getFirst()[1]).intValue();

                eventService.broadcast(new Event<>(EventType.GAME_FINISH,
                        new GameFinish(player.getUsername(), activeSubmissions, absoluteWinner, winnerPoints)));
            } else {
                // Prepare next turn rotation step name representation dynamically
                String nextUp = gameLogic.determineNextPlayer(activeSubmissions, game);

                // Broadcast round results breakdown payload
                eventService.broadcast(new Event<>(EventType.ROUND_END, roundEndDto));
            }
        } else {
            // Inform peers of single actions (sequential turn notification placeholder)
            eventService.broadcast(new Event<>(EventType.GENERATED,
                    new Generated(player.getUsername(), movePayload, null, currentRoundNum)));
        }
    }
}