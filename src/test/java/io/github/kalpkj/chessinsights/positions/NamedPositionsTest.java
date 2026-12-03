package io.github.kalpkj.chessinsights.positions;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * positions.opening_id says which opening names a position, if any. It's the
 * same fact as "an opening has this position's FEN", stored as a number so
 * queries can find the named positions through an index instead of matching
 * text against every position (#20). The database keeps it right itself,
 * whichever table is written first.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class NamedPositionsTest {

    // Made-up but valid positions (two kings), so no real game or opening has them.
    private static final String NAMED = "8/8/8/8/8/8/8/K6k w - -";
    private static final String UNNAMED = "8/8/8/8/8/8/8/K5k1 w - -";
    private static final String NAMED_LATER = "8/8/8/8/8/8/8/K4k2 w - -";

    // 1.d4, in the real Lichess list loaded by V9.
    private static final String AFTER_D4 = "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
    }

    @Test
    void namesAPositionWhenItsStored() {
        long opening = data.insertOpening("A00", "Test Opening", "1. a3", NAMED);

        long position = data.insertPosition(NAMED);

        assertThat(openingIdOf(position)).isEqualTo(opening);
    }

    @Test
    void leavesAPositionNoOpeningHasUnnamed() {
        long position = data.insertPosition(UNNAMED);

        assertThat(openingIdOf(position)).isNull();
    }

    @Test
    void namesAPositionStoredBeforeItsOpening() {
        long position = data.insertPosition(NAMED_LATER);

        long opening = data.insertOpening("A00", "Late Opening", "1. a3", NAMED_LATER);

        assertThat(openingIdOf(position)).isEqualTo(opening);
    }

    @Test
    void namesPositionsFromTheRealList() {
        // The position may already be stored by another test's import, so
        // store it only if it's missing.
        jdbc.update("INSERT INTO positions (fen) VALUES (?) ON CONFLICT (fen) DO NOTHING", AFTER_D4);

        String name = jdbc.queryForObject("""
                SELECT o.name FROM positions p JOIN openings o ON o.id = p.opening_id WHERE p.fen = ?
                """, String.class, AFTER_D4);

        assertThat(name).isEqualTo("Queen's Pawn Game");
    }

    private Long openingIdOf(long positionId) {
        return jdbc.queryForObject("SELECT opening_id FROM positions WHERE id = ?", Long.class, positionId);
    }
}
