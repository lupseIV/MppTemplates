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
 * For multi-round games (Anagrame, Razboi rounds, Ghiceste turns).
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

    @Transactional
    public Round initFirstRound(Game game) {
        return initFirstRound(game, null);
    }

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

    @Transactional
    public boolean advanceRound(Game game) {
        return advanceRound(game, null);
    }

    @Transactional
    public boolean advanceRound(Game game, String nextRoundData) {
        Round current = getCurrentRound(game);
        if (current != null) {
            current.setCompleted(true);
            roundRepo.update(current);
        }

        boolean isLast = game.getCurrentRound() >= game.getTotalRounds();
        if (isLast) {
            log.info("Last round completed: gameId={}", game.getId());
            return true;
        }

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

    public Round getCurrentRound(Game game) {
        return roundRepo.findByGameIdAndRoundNumber(game.getId(), game.getCurrentRound())
                .orElse(null);
    }

    public List<Round> getAllRounds(Long gameId) {
        return roundRepo.findByGameId(gameId);
    }

    public boolean isLastRound(Game game) {
        return game.getCurrentRound() >= game.getTotalRounds();
    }

    public int getRoundPoints(Long gameId, Long playerId, Long roundId) {
        return choiceRepo.findByGameIdAndPlayerIdAndRoundId(gameId, playerId, roundId).stream()
                .mapToInt(c -> c.getPoints() != null ? c.getPoints() : 0)
                .sum();
    }
}
