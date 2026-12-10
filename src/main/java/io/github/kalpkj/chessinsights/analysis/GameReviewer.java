package io.github.kalpkj.chessinsights.analysis;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import io.github.kalpkj.chessinsights.engine.Engine;
import io.github.kalpkj.chessinsights.engine.EngineException;
import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.insights.GameOpened;

/**
 * Reviews a game the first time it's opened: asks Stockfish for the best
 * move and the evaluation of each of its positions not seen before, in the
 * background, on the analysis thread. The replay judges each move from them.
 */
@Component
class GameReviewer {

    /**
     * Shallower than the leaks' 18: a game has about 80 positions, and this
     * reviews one in about a tenth of a second, so a whole game in seconds.
     */
    static final int DEPTH = 12;

    private static final Logger log = LoggerFactory.getLogger(GameReviewer.class);

    private final GameReviews reviews;
    private final Supplier<Engine> engine;
    private final Executor executor;

    @Autowired
    GameReviewer(GameReviews reviews, ObjectProvider<Engine> engines,
            @Qualifier("analysisExecutor") Executor executor) {
        this(reviews, engines::getIfAvailable, executor);
    }

    GameReviewer(GameReviews reviews, Supplier<Engine> engine, Executor executor) {
        this.reviews = reviews;
        this.engine = engine;
        this.executor = executor;
    }

    @EventListener
    void gameOpened(GameOpened event) {
        executor.execute(() -> review(event.gameId()));
    }

    /** Evaluates the game's waiting positions, and says how many. */
    int review(long gameId) {
        List<PositionToReview> waiting = reviews.waiting(gameId);
        if (waiting.isEmpty()) {
            return 0;
        }
        Engine chess;
        try {
            chess = engine.get();
        } catch (RuntimeException e) {
            log.warn("Couldn't start the chess engine to review game {}: {}", gameId, e.getMessage());
            return 0;
        }
        if (chess == null) {
            return 0;
        }
        int done = 0;
        for (PositionToReview position : waiting) {
            try {
                List<EngineMove> best = chess.topMoves(position.fen(), 1, DEPTH);
                if (best.isEmpty()) {
                    reviews.save(position.positionId(), chess.name(), DEPTH, null, null);
                } else {
                    EngineMove move = best.get(0);
                    reviews.save(position.positionId(), chess.name(), DEPTH, move, Notation.san(position.fen(), move.uci()));
                }
            } catch (EngineException e) {
                log.warn("Stopped reviewing game {} after {} of {} positions: {}", gameId, done, waiting.size(),
                        e.getMessage());
                return done;
            }
            done++;
        }
        log.info("Reviewed game {}: {} new positions", gameId, done);
        return done;
    }
}
