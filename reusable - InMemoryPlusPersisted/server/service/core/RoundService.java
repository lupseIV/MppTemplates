package mpp.server.service.core;

import mpp.model.Game;
import mpp.model.Round;
import mpp.repository.ChoiceRepository;
import mpp.repository.GameRepository;
import mpp.repository.RoundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Round progression — init, advance, query.
 * All state from Game.currentRound + Round entities. No in-memory maps.
 *
 * For no-round games (X-O, Groapa, Indiciu): don't use this service.
 *
 * Adapt per subject:
 *   - Set totalRounds via GameService.createGame()
 *   - Store round-specific data in Round.roundData (e.g. the letter for TOM)
 */
@Service
public class RoundService {

    private static final Logger log = LoggerFactory.getLogger(RoundService.class);

    private final RoundRepository roundRepo;
    private final GameRepository gameRepo;
    private final ChoiceRepository choiceRepo;

    public RoundService(RoundRepository roundRepo,
                        GameRepository gameRepo,
                        ChoiceRepository choiceRepo) {
        this.roundRepo = roundRepo;
        this.gameRepo = gameRepo;
        this.choiceRepo = choiceRepo;
    }

    // ── Init ────────────────────────────────────────────────────────────

    /**
     * Create the first round for a game.
     * Call once after game starts.
     */
    @Transactional
    public Round initFirstRound(Game game) {
        Round round = Round.builder()
                .game(game)
                .roundNumber(1)
                .build();
        round = roundRepo.save(round);
        game.setCurrentRound(1);
        gameRepo.update(game);
        log.info("First round created: gameId={}, roundId={}", game.getId(), round.getId());
        return round;
    }

    /**
     * Create the first round with round-specific data.
     * E.g. for TOM: roundData = "A" (the letter).
     */
    @Transactional
    public Round initFirstRound(Game game, String roundData) {
        Round round = Round.builder()
                .game(game)
                .roundNumber(1)
                .roundData(roundData)
                .build();
        round = roundRepo.save(round);
        game.setCurrentRound(1);
        gameRepo.update(game);
        log.info("First round created: gameId={}, roundData={}", game.getId(), roundData);
        return round;
    }

    // ── Advance ─────────────────────────────────────────────────────────

    /**
     * End current round and advance to the next.
     * Marks current round as completed, creates next round entity.
     *
     * @return true if that was the last round (game should end)
     */
    @Transactional
    public boolean advanceRound(Game game) {
        return advanceRound(game, null);
    }

    /**
     * End current round and advance, with round data for the next round.
     */
    @Transactional
    public boolean advanceRound(Game game, String nextRoundData) {
        // Mark current round as completed
        Round current = getCurrentRound(game);
        if (current != null) {
            current.setCompleted(true);
            roundRepo.update(current);
        }

        boolean isLast = game.getCurrentRound() >= game.getTotalRounds();

        if (isLast) {
            log.info("Last round completed: gameId={}, round={}/{}",
                    game.getId(), game.getCurrentRound(), game.getTotalRounds());
            return true;
        }

        // Create next round
        int nextNum = game.getCurrentRound() + 1;
        Round next = Round.builder()
                .game(game)
                .roundNumber(nextNum)
                .roundData(nextRoundData)
                .build();
        next = roundRepo.save(next);

        game.setCurrentRound(nextNum);
        gameRepo.update(game);

        log.info("Round advanced: gameId={}, now={}/{}", game.getId(), nextNum, game.getTotalRounds());
        return false;
    }

    // ── Query ───────────────────────────────────────────────────────────

    /**
     * Get the current Round entity for a game.
     */
    public Round getCurrentRound(Game game) {
        return roundRepo.findByGameIdAndRoundNumber(game.getId(), game.getCurrentRound())
                .orElse(null);
    }

    /**
     * Get all rounds for a game, ordered by roundNumber.
     */
    public List<Round> getAllRounds(Long gameId) {
        return roundRepo.findByGameId(gameId);
    }

    /**
     * Check if current round is the last.
     */
    public boolean isLastRound(Game game) {
        return game.getCurrentRound() >= game.getTotalRounds();
    }

    /**
     * Compute total points for a player in a specific round.
     */
    public int getRoundPoints(Long gameId, Long playerId, Long roundId) {
        return choiceRepo.findByGameIdAndPlayerIdAndRoundId(gameId, playerId, roundId).stream()
                .mapToInt(c -> c.getPoints() != null ? c.getPoints() : 0)
                .sum();
    }
}
