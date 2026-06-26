package mpp.server.service;

import mpp.model.Choice;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.RoundRepository;
import mpp.server.service.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * ══════════════════════════════════════════════════════════════════
 * EXAMPLE — How to compose LobbyService + TurnService + RoundService
 * + GameSessionService into a complete game.
 *
 * This is a REFERENCE showing the composition pattern. Copy this
 * file, rename it (e.g. AnagrameGameService, AvioaneGameService),
 * and replace processMove() with your subject's game logic.
 *
 * ── WHAT TO MODIFY PER SUBJECT ──────────────────────────────────
 *   - processMove(): THIS is where your game rules go.
 *   - joinAndSetup(): change what happens after lobby is ready.
 *   - Constructor: only inject the services you actually need.
 * ══════════════════════════════════════════════════════════════════
 */
@Service
public class TurnBasedGameService {

    private static final Logger log = LoggerFactory.getLogger(TurnBasedGameService.class);

    private final LobbyService lobbyService;
    private final TurnService turnService;
    private final RoundService roundService;
    private final GameSessionService sessionService;
    private final ChoiceRepository choiceRepo;
    private final RoundRepository roundRepo;

    public TurnBasedGameService(LobbyService lobbyService,
                                TurnService turnService,
                                RoundService roundService,
                                GameSessionService sessionService,
                                ChoiceRepository choiceRepo,
                                RoundRepository roundRepo) {
        this.lobbyService = lobbyService;
        this.turnService = turnService;
        this.roundService = roundService;
        this.sessionService = sessionService;
        this.choiceRepo = choiceRepo;
        this.roundRepo = roundRepo;
    }

    // ── Create + Join ───────────────────────────────────────────────────

    @Transactional
    public Long createGame(int requiredPlayers) {
        Long gameId = sessionService.createGame();
        lobbyService.createLobby(gameId, requiredPlayers);
        return gameId;
    }

    @Transactional
    public void join(Long gameId, String alias) {
        LobbyService.Lobby lobby = lobbyService.joinLobby(gameId, alias);

        if (lobby.ready) {
            List<String> players = lobbyService.getPlayerOrder(gameId);
            int totalRounds = 3; // adapt per subject

            sessionService.startGame(gameId, players);
            turnService.initTurns(gameId, players);
            roundService.initRounds(gameId, totalRounds, players);

            // TODO: subject-specific setup
            // e.g. load configs, deal cards, set board values, assign targets
        }
    }

    // ── Process move ────────────────────────────────────────────────────

    /**
     * Process a player's move.
     *
     * ★ THIS IS THE METHOD YOU REWRITE PER SUBJECT ★
     *
     * Default: board game — generate random number, advance position.
     * Replace with your logic: grid guess, word validation, card play, etc.
     */
    @Transactional
    public MoveEvent processMove(Long gameId, String alias) {
        turnService.validateTurn(gameId, alias);

        // ── YOUR GAME LOGIC HERE ────────────────────────────────────
        GameSessionService.GameSession session = sessionService.getSession(gameId);
        @SuppressWarnings("unchecked")
        List<Integer> boardValues = session.get("boardValues");
        @SuppressWarnings("unchecked")
        Map<String, Integer> positions = session.get("positions");

        int boardSize = boardValues != null ? boardValues.size() : 6;
        int generated = new Random().nextInt(boardSize) + 1;
        int oldPos = positions != null ? positions.getOrDefault(alias, 0) : 0;
        int newPos = oldPos + generated;
        int points;
        String result;

        if (newPos > boardSize) {
            newPos = 0;
            points = 10;
            result = "WRAPPED";
        } else {
            points = boardValues != null ? boardValues.get(newPos - 1) : 0;
            result = "FREE";
        }

        if (positions != null) positions.put(alias, newPos);
        // ── END GAME LOGIC ──────────────────────────────────────────

        // Persist choice to DB
        Long roundEntityId = roundService.getCurrentRoundEntityId(gameId);
        Round roundEntity = roundEntityId != null
                ? roundRepo.findById(roundEntityId).orElse(null) : null;

        Choice choice = Choice.builder()
                .game(sessionService.getSession(gameId).get("gameEntity"))
                .round(roundEntity)
                .player(session.get("playerEntity_" + alias))
                .value(String.valueOf(generated))
                .row(newPos)
                .result(result)
                .points(points)
                .build();
        choiceRepo.save(choice);
        log.info("Choice persisted: gameId={}, alias={}, value={}, points={}", gameId, alias, generated, points);

        // Record points
        roundService.addPoints(gameId, alias, points);

        // Advance turn, check round end
        boolean roundOver = turnService.recordMoveAndAdvance(gameId, alias);

        String nextTurn = roundOver ? null : turnService.getCurrentTurn(gameId);

        MoveEvent event = new MoveEvent(gameId, roundService.getCurrentRound(gameId),
                alias, String.valueOf(generated), newPos, result, points,
                roundService.getTotalScores(gameId).getOrDefault(alias, 0), nextTurn);

        if (roundOver) {
            boolean gameOver = roundService.endRound(gameId);
            if (gameOver) {
                String winner = roundService.getOverallWinner(gameId);
                sessionService.endGame(gameId, winner,
                        roundService.getTotalScores(gameId),
                        roundService.getRoundsWonCount(gameId));
                cleanup(gameId);
            } else {
                turnService.resetForNewRound(gameId);
            }
        }

        return event;
    }

    // ── Cleanup ─────────────────────────────────────────────────────────

    private void cleanup(Long gameId) {
        lobbyService.removeLobby(gameId);
        turnService.cleanup(gameId);
        roundService.cleanup(gameId);
    }
}
