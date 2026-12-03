package io.github.kalpkj.chessinsights.positions;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * The position graph is walked in both directions: forwards (the moves from
 * a position) and backwards (the games that reached a position). Each step
 * looks rows up by one of these columns, so each must be the first column of
 * some index, or every step reads a whole table. See docs/performance.md for
 * the timings that justified each index.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PositionGraphIndexesTest {

    // pg_index lists every index; indkey[0] is the number of its first column.
    private static final String INDEXES_LED_BY = """
            SELECT count(*)
            FROM pg_index i
            JOIN pg_class t     ON t.oid = i.indrelid
            JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = i.indkey[0]
            WHERE t.relname = ? AND a.attname = ?
            """;

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest(name = "{0}.{1}")
    @CsvSource({
            "moves,      from_position_id",  // forwards: the moves from a position
            "moves,      to_position_id",    // backwards: the moves that lead to a position
            "game_moves, move_id",           // backwards: the games that played a move
            "game_moves, game_id",           // a game's moves, in order
            "positions,  opening_id",        // the named positions (#20)
    })
    void canFindRowsByEachColumnTheGraphIsWalkedBy(String table, String column) {
        Integer indexes = jdbc.queryForObject(INDEXES_LED_BY, Integer.class, table, column);

        assertThat(indexes).as("indexes whose first column is %s.%s", table, column).isPositive();
    }
}
