package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The rules V17 puts on saved engine analyses. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class AnalysesSchemaTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private long position;

    @BeforeEach
    void anAnalysedPosition() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM positions");
        position = new TestData(jdbc).insertPosition(AFTER_E4_E5);
        jdbc.update("INSERT INTO position_analyses VALUES (?, 'Stockfish 19', 18, now())", position);
    }

    @Test
    void keepsAMoveWithEitherCentipawnsOrAMate() {
        move("g1f3", "Nf3", 1, 20, null);
        move("f1c4", "Bc4", 2, null, 5);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM analysed_moves", Integer.class)).isEqualTo(2);
    }

    @Test
    void keepsAMoveThatWasOnlyEvaluatedWithoutARank() {
        move("e1e2", "Ke2", null, -150, null);

        assertThat(jdbc.queryForObject("SELECT rank FROM analysed_moves", Integer.class)).isNull();
    }

    @Test
    void refusesBothCentipawnsAndAMateOrNeither() {
        assertThatThrownBy(() -> move("g1f3", "Nf3", 1, 20, 3)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> move("g1f3", "Nf3", 1, null, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesMateInNothing() {
        assertThatThrownBy(() -> move("g1f3", "Nf3", 1, null, 0)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesRanksOutsideOneToThree() {
        assertThatThrownBy(() -> move("g1f3", "Nf3", 0, 20, null)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> move("g1f3", "Nf3", 4, 20, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesTwoMovesWithTheSameRank() {
        move("g1f3", "Nf3", 1, 20, null);

        assertThatThrownBy(() -> move("b1c3", "Nc3", 1, 10, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesMovesThatArentUciAndSan() {
        assertThatThrownBy(() -> move("Nf3", "Nf3", 1, 20, null)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> move("g1f3", "g1f3", 1, 20, null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAMoveForAPositionThatWasntAnalysed() {
        long other = new TestData(jdbc).insertPosition("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO analysed_moves VALUES (?, 'e2e4', 'e4', 1, 30, NULL)", other))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void forgetsTheAnalysisWithItsPosition() {
        move("g1f3", "Nf3", 1, 20, null);

        jdbc.update("DELETE FROM positions WHERE id = ?", position);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM position_analyses", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM analysed_moves", Integer.class)).isZero();
    }

    private void move(String uci, String san, Integer rank, Integer centipawns, Integer mate) {
        jdbc.update("INSERT INTO analysed_moves (position_id, uci, san, rank, centipawns, mate) VALUES (?, ?, ?, ?, ?, ?)",
                position, uci, san, rank, centipawns, mate);
    }
}
