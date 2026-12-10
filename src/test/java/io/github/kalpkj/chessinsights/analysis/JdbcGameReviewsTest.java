package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.importing.TestMoves;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/** Saved position evaluations (V20), against the real test database. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcGameReviewsTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private GameReviews reviews;
    private long game;

    @BeforeEach
    void aGameOfTwoMoves() {
        jdbc.update("DELETE FROM games");
        TestData data = new TestData(jdbc);
        reviews = new JdbcGameReviews(jdbc);
        game = data.insertGame();
        data.insertMoves(game, TestMoves.of("1. e4 e5"));
    }

    @Test
    void waitsForEveryPositionOfTheGameFromTheStart() {
        assertThat(reviews.waiting(game)).extracting(PositionToReview::fen).hasSize(3).startsWith(START);
    }

    @Test
    void waitsNoLongerForAPositionOnceItsSaved() {
        PositionToReview start = reviews.waiting(game).get(0);

        reviews.save(start.positionId(), "Stockfish 19", 12, new EngineMove(1, "e2e4", Evaluation.centipawns(30)), "e4");

        assertThat(reviews.waiting(game)).hasSize(2).noneMatch(p -> p.positionId() == start.positionId());
        assertThat(jdbc.queryForObject("SELECT best_san FROM position_evaluations WHERE position_id = ?",
                String.class, start.positionId())).isEqualTo("e4");
    }

    @Test
    void savesTheEndOfAGameWithoutAMoveAndTwiceWithoutComplaint() {
        PositionToReview start = reviews.waiting(game).get(0);

        reviews.save(start.positionId(), "Stockfish 19", 12, null, null);
        reviews.save(start.positionId(), "Stockfish 19", 12, null, null);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM position_evaluations WHERE best_uci IS NULL",
                Integer.class)).isEqualTo(1);
    }
}
