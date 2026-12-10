package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.insights.GameOpened;

class GameReviewerTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";
    private static final String MATED = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq -";

    private final FakeGameReviews reviews = new FakeGameReviews();
    private final List<Runnable> handedToExecutor = new ArrayList<>();
    private final FakeEngine engine = new FakeEngine()
            .knows(START, new EngineMove(1, "e2e4", Evaluation.centipawns(30)));

    @Test
    void evaluatesEachWaitingPositionOnceAndSavesTheBestMove() {
        reviews.waiting.add(new PositionToReview(1, START));

        assertThat(reviewer(engine).review(42)).isEqualTo(1);

        assertThat(reviews.saved).containsExactly("1 e2e4 e4 30 null depth " + GameReviewer.DEPTH);
        assertThat(engine.asked).containsExactly("top 1 at depth " + GameReviewer.DEPTH + ": " + START);
    }

    @Test
    void savesAPositionWithNoMovesAsTheEndOfTheGame() {
        reviews.waiting.add(new PositionToReview(2, MATED));

        reviewer(engine).review(42);

        assertThat(reviews.saved).containsExactly("2 none");
    }

    @Test
    void doesNothingWithoutAnEngine() {
        reviews.waiting.add(new PositionToReview(1, START));

        assertThat(reviewer(null).review(42)).isZero();
        assertThat(reviews.saved).isEmpty();
    }

    @Test
    void reviewsInTheBackgroundWhenAGameIsOpened() {
        reviews.waiting.add(new PositionToReview(1, START));

        reviewer(engine).gameOpened(new GameOpened(42));

        assertThat(reviews.saved).isEmpty();
        handedToExecutor.get(0).run();
        assertThat(reviews.saved).hasSize(1);
        assertThat(reviews.askedGame).isEqualTo(42);
    }

    private GameReviewer reviewer(FakeEngine anEngine) {
        Executor holding = handedToExecutor::add;
        return new GameReviewer(reviews, () -> anEngine, holding);
    }

    /** Remembers what was saved, as short strings. */
    static class FakeGameReviews implements GameReviews {

        final List<PositionToReview> waiting = new ArrayList<>();
        final List<String> saved = new ArrayList<>();
        long askedGame;

        @Override
        public List<PositionToReview> waiting(long gameId) {
            askedGame = gameId;
            return List.copyOf(waiting);
        }

        @Override
        public void save(long positionId, String engineName, int depth, EngineMove best, String bestSan) {
            saved.add(best == null ? positionId + " none"
                    : positionId + " " + best.uci() + " " + bestSan + " " + best.evaluation().centipawns() + " "
                            + best.evaluation().mate() + " depth " + depth);
        }
    }
}
