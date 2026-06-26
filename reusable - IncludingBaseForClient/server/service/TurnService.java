package mpp.server.service;

import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Turn management service.
 *
 * Supports TWO modes via the `simultaneousMode` flag:
 *
 * ── SEQUENTIAL MODE (default, simultaneousMode = false) ─────────
 *   Players take turns one at a time in order. TURN_CHANGED is
 *   broadcast after each move so the UI shows whose turn it is.
 *   validateTurn() enforces strict ordering.
 *
 *   Use for: avioane, barcute, X-O, ghiceste cuvantul, joc mutari,
 *   anagrame — any subject where players act one after another.
 *
 * ── SIMULTANEOUS MODE (simultaneousMode = true) ─────────────────
 *   ALL players submit their move independently, in any order,
 *   without seeing others' choices. No TURN_CHANGED is broadcast
 *   between moves. validateTurn() only checks "hasn't already moved"
 *   (not "is it your turn"). Results are revealed only after
 *   everyone has submitted (hasEveryoneMoved() returns true).
 *
 *   Use for: razboi (all pick a card, then reveal), cauta obiecte
 *   (all propose a position, then results shown), TOM (all submit
 *   country/city/sea, then server validates).
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - Turn order: default is join order. Change for random/winner-first.
 *   - Skip logic: add conditions for eliminated players if needed.
 *   - For jury subjects: use JuryScoringService instead.
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class TurnService {

    private static final Logger log = LoggerFactory.getLogger(TurnService.class);

    private final EventService eventService;

    /** Per-game turn state */
    private final Map<Long, TurnState> turnStates = new ConcurrentHashMap<>();

    public TurnService(EventService eventService) {
        this.eventService = eventService;
    }

    // ── Turn state ──────────────────────────────────────────────────────

    public static class TurnState {
        public Long gameId;
        public List<String> playerOrder;       // fixed order (from lobby join order)
        public int currentIndex = 0;           // index into playerOrder (sequential mode only)
        public Set<String> movedThisRound = new HashSet<>();

        /**
         * FALSE (default) = sequential: one player at a time, strict turn order.
         * TRUE = simultaneous: all players submit independently, reveal together.
         */
        public boolean simultaneousMode = false;

        /**
         * Stores submitted moves in simultaneous mode.
         * Key = alias, Value = whatever the player submitted (as string).
         * Only populated in simultaneous mode. Cleared each round.
         * Use this to reveal all moves at once when everyone has submitted.
         */
        public Map<String, String> pendingMoves = new LinkedHashMap<>();

        public String getCurrentAlias() {
            if (playerOrder == null || playerOrder.isEmpty()) return null;
            return playerOrder.get(currentIndex % playerOrder.size());
        }
    }

    // ── Initialize ──────────────────────────────────────────────────────

    /**
     * Set up turn tracking for a game in SEQUENTIAL mode (default).
     * Call after lobby is ready and game starts.
     */
    public TurnState initTurns(Long gameId, List<String> playerOrder) {
        return initTurns(gameId, playerOrder, false);
    }

    /**
     * Set up turn tracking with explicit mode choice.
     *
     * @param gameId           the game
     * @param playerOrder      ordered list of player aliases
     * @param simultaneousMode true = all players act at once; false = one at a time
     */
    public TurnState initTurns(Long gameId, List<String> playerOrder, boolean simultaneousMode) {
        TurnState state = new TurnState();
        state.gameId = gameId;
        state.playerOrder = new ArrayList<>(playerOrder);
        state.currentIndex = 0;
        state.simultaneousMode = simultaneousMode;
        turnStates.put(gameId, state);

        if (!simultaneousMode) {
            // Sequential: broadcast who goes first
            eventService.broadcast(new Event<>(EventType.TURN_CHANGED, state.getCurrentAlias()));
        }
        // Simultaneous: no TURN_CHANGED — everyone can act immediately

        return state;
    }

    // ── Validate turn ───────────────────────────────────────────────────

    /**
     * Check if this player can move right now.
     *
     * Sequential mode: must be their turn AND not already moved.
     * Simultaneous mode: only checks not already moved (anyone can submit anytime).
     */
    public void validateTurn(Long gameId, String alias) {
        TurnState state = getState(gameId);

        if (state.movedThisRound.contains(alias)) {
            throw new RuntimeException("Already moved this round");
        }

        // Sequential mode: enforce strict turn order
        if (!state.simultaneousMode) {
            if (!alias.equals(state.getCurrentAlias())) {
                throw new RuntimeException("Not your turn. Current turn: " + state.getCurrentAlias());
            }
        }
        // Simultaneous mode: no ordering check — anyone can go
    }

    // ── Record move & advance ───────────────────────────────────────────

    /**
     * Mark that a player has made their move.
     * Returns true if ALL players have moved this round (round complete).
     *
     * Sequential mode: advances to the next player and broadcasts TURN_CHANGED.
     * Simultaneous mode: silently records the move. No broadcast until all are in.
     *   The caller should check the return value and, when true, reveal all moves
     *   using getPendingMoves().
     *
     * @param gameId the game
     * @param alias  who moved
     * @param moveValue (simultaneous only) string representation of the move,
     *                  stored in pendingMoves for batch reveal. Pass null in sequential mode.
     */
    public boolean recordMoveAndAdvance(Long gameId, String alias, String moveValue) {
        TurnState state = getState(gameId);
        state.movedThisRound.add(alias);

        if (state.simultaneousMode && moveValue != null) {
            state.pendingMoves.put(alias, moveValue);
        }

        // Check if round is complete
        if (state.movedThisRound.size() >= state.playerOrder.size()) {
            return true; // round over — caller should reveal results / use RoundService.endRound()
        }

        if (!state.simultaneousMode) {
            // Sequential: advance to next player
            advanceToNext(state);
            eventService.broadcast(new Event<>(EventType.TURN_CHANGED, state.getCurrentAlias()));
        }
        // Simultaneous: stay quiet — wait for remaining players

        return false;
    }

    /**
     * Convenience overload for sequential mode (no moveValue needed).
     */
    public boolean recordMoveAndAdvance(Long gameId, String alias) {
        return recordMoveAndAdvance(gameId, alias, null);
    }

    // ── Simultaneous mode: get all pending moves for reveal ─────────────

    /**
     * Get all moves submitted this round (simultaneous mode only).
     * Call this when hasEveryoneMoved() returns true to reveal all at once.
     *
     * Returns alias → moveValue map in submission order.
     */
    public Map<String, String> getPendingMoves(Long gameId) {
        return Map.copyOf(getState(gameId).pendingMoves);
    }

    // ── New round ───────────────────────────────────────────────────────

    /**
     * Reset turn tracking for a new round.
     * Clears movedThisRound and pendingMoves.
     */
    public void resetForNewRound(Long gameId) {
        TurnState state = getState(gameId);
        state.movedThisRound.clear();
        state.pendingMoves.clear();
        state.currentIndex = 0;

        if (!state.simultaneousMode) {
            eventService.broadcast(new Event<>(EventType.TURN_CHANGED, state.getCurrentAlias()));
        }
    }

    // ── Query ───────────────────────────────────────────────────────────

    public String getCurrentTurn(Long gameId) {
        return getState(gameId).getCurrentAlias();
    }

    public boolean isSimultaneous(Long gameId) {
        return getState(gameId).simultaneousMode;
    }

    public boolean hasEveryoneMoved(Long gameId) {
        TurnState state = getState(gameId);
        return state.movedThisRound.size() >= state.playerOrder.size();
    }

    public TurnState getState(Long gameId) {
        TurnState state = turnStates.get(gameId);
        if (state == null) throw new RuntimeException("Turn state not found for game: " + gameId);
        return state;
    }

    public void cleanup(Long gameId) {
        turnStates.remove(gameId);
    }

    // ── Internal ────────────────────────────────────────────────────────

    private void advanceToNext(TurnState state) {
        int size = state.playerOrder.size();
        for (int i = 0; i < size; i++) {
            state.currentIndex = (state.currentIndex + 1) % size;
            if (!state.movedThisRound.contains(state.getCurrentAlias())) {
                return;
            }
        }
    }
}
