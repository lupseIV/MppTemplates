package mpp.server.service;

import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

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
 *   - totalRounds: set from config (e.g. N rounds for "joc mutari",
 *     3 rounds for "cauta obiecte", unlimited for "ghiceste cuvantul").
 *   - Round winner logic: default is most points this round. Change
 *     for subjects where winning means something else.
 *   - For subjects with NO rounds (avioane, X-O, memory): you DON'T
 *     need this service — track game-level score directly in
 *     GameSessionService.
 *   - roundData: use to store round-specific info (e.g. the letter
 *     for TOM, the target word for anagrame, etc.).
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class RoundService {

    private static final Logger log = LoggerFactory.getLogger(RoundService.class);

    private final EventService eventService;

    /** Per-game round state */
    private final Map<Long, RoundState> roundStates = new ConcurrentHashMap<>();

    public RoundService(EventService eventService) {
        this.eventService = eventService;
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
    }

    // ── Initialize ──────────────────────────────────────────────────────

    /**
     * Set up round tracking for a game.
     *
     * @param gameId      the game
     * @param totalRounds how many rounds (e.g. N for "joc mutari", 3 for "cauta obiecte")
     * @param players     list of player aliases (for initializing score maps)
     */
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
        roundStates.put(gameId, state);
        return state;
    }

    // ── Add points ──────────────────────────────────────────────────────

    /**
     * Add points for a player in the current round.
     * Call this after processing a move in your game logic.
     */
    public void addPoints(Long gameId, String alias, int points) {
        RoundState state = getState(gameId);
        state.roundScores
                .computeIfAbsent(state.currentRound, k -> new LinkedHashMap<>())
                .merge(alias, points, Integer::sum);
        state.totalScores.merge(alias, points, Integer::sum);
    }

    // ── End round ───────────────────────────────────────────────────────

    /**
     * End the current round. Computes round winner, broadcasts ROUND_ENDED.
     * Returns true if this was the last round (game over).
     */
    public boolean endRound(Long gameId) {
        RoundState state = getState(gameId);

        // Find round winner (most points this round)
        Map<String, Integer> thisRoundScores = state.roundScores
                .getOrDefault(state.currentRound, Map.of());
        String roundWinner = thisRoundScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
        state.roundWinners.put(state.currentRound, roundWinner);

        boolean isLastRound = state.currentRound >= state.totalRounds;

        // Broadcast
        eventService.broadcast(new Event<>(EventType.ROUND_ENDED,
                new RoundEndEvent(gameId, state.currentRound, state.totalRounds,
                        Map.copyOf(thisRoundScores), Map.copyOf(state.totalScores),
                        roundWinner, isLastRound)));

        if (!isLastRound) {
            // Advance to next round
            state.currentRound++;
            state.roundScores.put(state.currentRound, new LinkedHashMap<>());
            for (String alias : state.totalScores.keySet()) {
                state.roundScores.get(state.currentRound).put(alias, 0);
            }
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
