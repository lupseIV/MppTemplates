package mpp.server.service;

import mpp.model.Game;
import mpp.model.Round;
import mpp.repository.GameRepository;
import mpp.repository.RoundRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Round progression & per-round scoring service.
 *
 * Handles: tracking current round, per-round scores, round-end
 * detection, advancing to next round, computing round winners.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - totalRounds: set from config (3 for most subjects).
 *   - Round winner logic: default is most points this round.
 *   - For subjects with NO rounds: skip this service.
 *   - roundData: use to store round-specific info.
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class RoundService {

    private static final Logger log = LoggerFactory.getLogger(RoundService.class);

    private final EventService eventService;
    private final RoundRepository roundRepo;
    private final GameRepository gameRepo;

    /** Per-game round state */
    private final Map<Long, RoundState> roundStates = new ConcurrentHashMap<>();

    public RoundService(EventService eventService,
                        RoundRepository roundRepo,
                        GameRepository gameRepo) {
        this.eventService = eventService;
        this.roundRepo = roundRepo;
        this.gameRepo = gameRepo;
    }

    // ── Round state ─────────────────────────────────────────────────────

    public static class RoundState {
        public Long gameId;
        public int currentRound = 1;
        public int totalRounds;
        /** Per-round scores: roundNumber → (alias → points earned that round) */
        public Map<Integer, Map<String, Integer>> roundScores = new LinkedHashMap<>();
        /** Running totals: alias → cumulative points across all rounds */
        public Map<String, Integer> totalScores = new LinkedHashMap<>();
        /** Per-round winners */
        public Map<Integer, String> roundWinners = new LinkedHashMap<>();
        /** Round entity IDs for DB persistence */
        public Map<Integer, Long> roundEntityIds = new LinkedHashMap<>();
    }

    // ── Initialize ──────────────────────────────────────────────────────

    @Transactional
    public RoundState initRounds(Long gameId, int totalRounds, List<String> players) {
        RoundState state = new RoundState();
        state.gameId = gameId;
        state.totalRounds = totalRounds;
        state.currentRound = 1;
        state.roundScores.put(1, new LinkedHashMap<>());
        for (String alias : players) {
            state.totalScores.put(alias, 0);
            state.roundScores.get(1).put(alias, 0);
        }

        // Persist first round entity
        Game game = gameRepo.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
        Round round = Round.builder()
                .game(game)
                .roundNumber(1)
                .build();
        round = roundRepo.save(round);
        state.roundEntityIds.put(1, round.getId());

        roundStates.put(gameId, state);
        log.info("Rounds initialized: gameId={}, totalRounds={}, players={}", gameId, totalRounds, players);
        return state;
    }

    // ── Add points ──────────────────────────────────────────────────────

    public void addPoints(Long gameId, String alias, int points) {
        RoundState state = getState(gameId);
        state.roundScores
                .computeIfAbsent(state.currentRound, k -> new LinkedHashMap<>())
                .merge(alias, points, Integer::sum);
        state.totalScores.merge(alias, points, Integer::sum);
        log.debug("Points added: gameId={}, alias={}, points={}, totalNow={}",
                gameId, alias, points, state.totalScores.get(alias));
    }

    // ── End round ───────────────────────────────────────────────────────

    @Transactional
    public boolean endRound(Long gameId) {
        RoundState state = getState(gameId);

        // Find round winner (most points this round)
        Map<String, Integer> thisRoundScores = state.roundScores
                .getOrDefault(state.currentRound, Map.of());
        String roundWinner = thisRoundScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
        state.roundWinners.put(state.currentRound, roundWinner);

        // Persist round result
        Long roundEntityId = state.roundEntityIds.get(state.currentRound);
        if (roundEntityId != null) {
            roundRepo.findById(roundEntityId).ifPresent(r -> {
                r.setCompleted(true);
                r.setDescription("Winner: " + roundWinner);
                roundRepo.update(r);
            });
        }

        boolean isLastRound = state.currentRound >= state.totalRounds;

        // Broadcast
        eventService.broadcast(new Event<>(EventType.ROUND_ENDED,
                new RoundEndEvent(gameId, state.currentRound, state.totalRounds,
                        Map.copyOf(thisRoundScores), Map.copyOf(state.totalScores),
                        roundWinner, isLastRound)));

        log.info("Round ended: gameId={}, round={}/{}, winner={}, gameOver={}",
                gameId, state.currentRound, state.totalRounds, roundWinner, isLastRound);

        if (!isLastRound) {
            // Advance to next round
            state.currentRound++;
            state.roundScores.put(state.currentRound, new LinkedHashMap<>());
            for (String alias : state.totalScores.keySet()) {
                state.roundScores.get(state.currentRound).put(alias, 0);
            }

            // Persist next round entity
            Game game = gameRepo.findById(gameId)
                    .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));
            Round nextRound = Round.builder()
                    .game(game)
                    .roundNumber(state.currentRound)
                    .build();
            nextRound = roundRepo.save(nextRound);
            state.roundEntityIds.put(state.currentRound, nextRound.getId());
        }

        return isLastRound;
    }

    // ── Query ───────────────────────────────────────────────────────────

    public int getCurrentRound(Long gameId) {
        return getState(gameId).currentRound;
    }

    public int getTotalRounds(Long gameId) {
        return getState(gameId).totalRounds;
    }

    public Map<String, Integer> getTotalScores(Long gameId) {
        return Map.copyOf(getState(gameId).totalScores);
    }

    public Map<String, Integer> getRoundScores(Long gameId, int round) {
        return Map.copyOf(getState(gameId).roundScores.getOrDefault(round, Map.of()));
    }

    public Long getCurrentRoundEntityId(Long gameId) {
        RoundState state = getState(gameId);
        return state.roundEntityIds.get(state.currentRound);
    }

    /** Count how many rounds each player has won */
    public Map<String, Integer> getRoundsWonCount(Long gameId) {
        RoundState state = getState(gameId);
        Map<String, Integer> wins = new LinkedHashMap<>();
        for (String alias : state.totalScores.keySet()) wins.put(alias, 0);
        for (String winner : state.roundWinners.values()) {
            if (winner != null) wins.merge(winner, 1, Integer::sum);
        }
        return wins;
    }

    /** Get overall winner (most total points) */
    public String getOverallWinner(Long gameId) {
        return getState(gameId).totalScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
    }

    public RoundState getState(Long gameId) {
        RoundState state = roundStates.get(gameId);
        if (state == null) throw new RuntimeException("Round state not found for game: " + gameId);
        return state;
    }

    public void cleanup(Long gameId) {
        roundStates.remove(gameId);
    }
}
