package mpp.server.service;

import mpp.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * ══════════════════════════════════════════════════════════════════
 * MAIN GAME SERVICE — copy this, rename, and fill in your game logic.
 *
 * This is the ONLY file you rewrite per subject.
 * All other core services stay untouched.
 *
 * The only in-memory map is activeWebSockets (connected users).
 * All game state lives in the database.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   1. Constants: REQUIRED_PLAYERS, BOARD_SIZE, TOTAL_ROUNDS, etc.
 *   2. setupGame()         → load/create config after join
 *   3. processMove()       → ★ YOUR GAME LOGIC ★
 *   4. REST 1/2 methods    → add validation, custom filters
 *
 * ── SUPPORTED PATTERNS ──────────────────────────────────────────
 *   A. Sequential turns     → SIMULTANEOUS_MODE = false (default)
 *   B. Simultaneous choices → SIMULTANEOUS_MODE = true
 *   C. Config before start  → NEEDS_CONFIG = true
 *   D. Server deals hand    → configService.dealToPlayer() in setupGame()
 *   E. Max attempts         → MAX_ATTEMPTS != null
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class MainService {

    private static final Logger log = LoggerFactory.getLogger(MainService.class);

    private final EventService eventService;


    private final Set<String> activeWebsocketUsers = Collections.synchronizedSet(new HashSet<>());

    public MainService(EventService service) {
        this.eventService = service;
    }

    // ── WebSocket session tracking ──────────────────────────────────────

    public void registerUserActive(String username) {
        activeWebsocketUsers.add(username);
    }

    public void removeUserActive(String username) {
        activeWebsocketUsers.remove(username);
    }



    //game logic




}
