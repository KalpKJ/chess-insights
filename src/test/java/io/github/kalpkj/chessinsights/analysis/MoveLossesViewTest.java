package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The move_losses view (V18): what each analysed move gives up against the best. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class MoveLossesViewTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private long position;

    @BeforeEach
    void aPosition() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM positions");
        position = new TestData(jdbc).insertPosition(AFTER_E4_E5);
        jdbc.update("INSERT INTO position_analyses VALUES (?, 'Stockfish 19', 18, now())", position);
    }

    @Test
    void givesEachMovesCentipawnsBelowTheBest() {
        move("g1f3", "Nf3", 1, 45, null);
        move("b1c3", "Nc3", 2, 30, null);
        move("d1h5", "Qh5", null, -20, null);

        assertThat(losses()).containsExactlyInAnyOrderEntriesOf(Map.of("g1f3", 0, "b1c3", 15, "d1h5", 65));
    }

    @Test
    void countsAMateTheWayTheEngineCodeDoes() {
        move("d1h5", "Qh5", 1, null, 3);
        move("g1f3", "Nf3", 2, 200, null);

        int expected = Evaluation.mateIn(3).asCentipawns() - Evaluation.centipawns(200).asCentipawns();
        assertThat(losses()).containsEntry("d1h5", 0).containsEntry("g1f3", expected);
    }

    private Map<String, Integer> losses() {
        return jdbc.queryForList("SELECT uci, loss FROM move_losses WHERE position_id = ?", position).stream()
                .collect(Collectors.toMap(row -> (String) row.get("uci"), row -> ((Number) row.get("loss")).intValue()));
    }

    private void move(String uci, String san, Integer rank, Integer centipawns, Integer mate) {
        jdbc.update("INSERT INTO analysed_moves VALUES (?, ?, ?, ?, ?, ?)", position, uci, san, rank, centipawns, mate);
    }
}
