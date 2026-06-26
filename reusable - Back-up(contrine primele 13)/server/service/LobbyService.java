package mpp.server.service;

import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ══════════════════════════════════════════════════════════════════
 * REUSABLE — Lobby / player join service.
 *
 * Handles: creating lobbies, players joining, ready detection.
 * Identical across ALL multiplayer subjects. No game logic here.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - requiredPlayers: fixed at server start (N from config) or
 *     dynamic (first player sets it). Adapt joinLobby() accordingly.
 *   - Validation: change how you validate aliases (DB lookup, etc.)
 *   - onReady callback: what happens when lobby is full
 *     (e.g. load configs for "joc mutari", start immediately for
 *     "avioane", etc.)
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class LobbyService {

    private static final Logger log = LoggerFactory.getLogger(LobbyService.class);

    private final EventService eventService;
    // TODO: inject PlayerRepository to validate aliases
    // private final PlayerRepository playerRepo;

    /** Active lobbies: gameId → lobby state */
    private final Map<Long, Lobby> lobbies = new ConcurrentHashMap<>();

    public LobbyService(EventService eventService) {
        this.eventService = eventService;
    }

    // ── Lobby state ─────────────────────────────────────────────────────

    public static class Lobby {
        public Long gameId;
        public int requiredPlayers;
        public List<String> players = new ArrayList<>();  // join order preserved
        public boolean ready = false;

        public boolean isFull() { return players.size() >= requiredPlayers; }
    }

    // ── Create lobby ────────────────────────────────────────────────────

    /**
     * Create a new lobby for a game.
     * Call this once before players start joining.
     */
    public Lobby createLobby(Long gameId, int requiredPlayers) {
        Lobby lobby = new Lobby();
        lobby.gameId = gameId;
        lobby.requiredPlayers = requiredPlayers;
        lobbies.put(gameId, lobby);
        log.info("Lobby created: gameId={}, requiredPlayers={}", gameId, requiredPlayers);
        return lobby;
    }

    // ── Join lobby ──────────────────────────────────────────────────────

    /**
     * Player joins a lobby. Broadcasts PLAYER_JOINED.
     * When lobby is full, sets ready=true and broadcasts GAME_READY.
     *
     * @param gameId game to join
     * @param alias  player alias (must be a registered user)
     * @return the updated Lobby
     * @throws RuntimeException if alias invalid, already joined, or lobby full
     */
    public Lobby joinLobby(Long gameId, String alias) {
        // TODO: validate alias exists in DB
        // playerRepo.findByUsername(alias)
        //     .orElseThrow(() -> new RuntimeException("Jucatori insuficienti"));

        Lobby lobby = getLobby(gameId);

        if (lobby.players.contains(alias)) {
            throw new RuntimeException("Player already joined");
        }
        if (lobby.isFull()) {
            throw new RuntimeException("Game is full");
        }

        lobby.players.add(alias);

        boolean nowReady = lobby.isFull();
        if (nowReady) {
            lobby.ready = true;
        }

        // Broadcast
        eventService.broadcast(new Event<>(EventType.PLAYER_JOINED,
                new PlayerJoinedEvent(alias, lobby.players.size(),
                        lobby.requiredPlayers, List.copyOf(lobby.players), nowReady)));

        if (nowReady) {
            eventService.broadcast(new Event<>(EventType.GAME_READY, gameId));
            log.info("Lobby full, game ready: gameId={}", gameId);
        }

        return lobby;
    }

    // ── Query ───────────────────────────────────────────────────────────

    public Lobby getLobby(Long gameId) {
        Lobby lobby = lobbies.get(gameId);
        if (lobby == null) throw new RuntimeException("Lobby not found: " + gameId);
        return lobby;
    }

    public List<String> getPlayerOrder(Long gameId) {
        return List.copyOf(getLobby(gameId).players);
    }

    public boolean isReady(Long gameId) {
        return getLobby(gameId).ready;
    }

    public void removeLobby(Long gameId) {
        lobbies.remove(gameId);
    }
}
