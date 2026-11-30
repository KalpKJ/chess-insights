package io.github.kalpkj.chessinsights.openings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * Tests the openings table and the Lichess opening list loaded into it:
 * every opening's position is stored as the same FEN text as the positions
 * table uses, so a position's opening is found by matching that text.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class OpeningsSchemaTest {

    // 1.d4 d5 2.Nf3, the position from the transposition test in PositionsSchemaTest.
    private static final String QUEENS_PAWN_WITH_NF3 = "rnbqkbnr/ppp1pppp/8/3p4/3P4/5N2/PPP1PPPP/RNBQKB1R b KQkq -";
    private static final String NAJDORF = "rnbqkb1r/1p2pppp/p2p1n2/8/3NP3/2N5/PPP2PPP/R1BQKB1R w KQkq -";
    // A legal position that isn't a named opening: 1.a3 a6 2.h3 h6.
    private static final String NOT_AN_OPENING = "rnbqkbnr/1pppppp1/p6p/8/8/P6P/1PPPPPP1/RNBQKBNR w KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
    }

    // --- the loaded list ---

    @Test
    void loadsEveryOpeningInTheLichessList() {
        Integer openings = jdbc.queryForObject("SELECT count(*) FROM openings", Integer.class);

        assertThat(openings).isEqualTo(3865);
    }

    @Test
    void keepsApostrophesAndAccentsInNames() {
        Integer found = jdbc.queryForObject(
                "SELECT count(*) FROM openings WHERE name IN ('King''s Gambit', 'Kádas Opening')", Integer.class);

        assertThat(found).isEqualTo(2);
    }

    @Test
    void namesThePositionWhicheverMoveOrderReachedIt() {
        // Both 1.Nf3 d5 2.d4 and 1.d4 d5 2.Nf3 end here (the transposition in
        // PositionsSchemaTest); the name depends only on the position.
        long position = data.insertPosition(QUEENS_PAWN_WITH_NF3);

        Map<String, Object> opening = jdbc.queryForMap("""
                SELECT o.eco, o.name
                FROM positions p
                JOIN openings o ON o.fen = p.fen
                WHERE p.id = ?
                """, position);

        assertThat(opening).containsEntry("eco", "D02")
                .containsEntry("name", "Queen's Pawn Game: Zukertort Variation");
    }

    @Test
    void looksUpAWellKnownOpening() {
        long position = data.insertPosition(NAJDORF);

        String name = jdbc.queryForObject(
                "SELECT o.name FROM positions p JOIN openings o ON o.fen = p.fen WHERE p.id = ?",
                String.class, position);

        assertThat(name).isEqualTo("Sicilian Defense: Najdorf Variation");
    }

    @Test
    void findsNoNameForAPositionThatIsNotAnOpening() {
        long position = data.insertPosition(NOT_AN_OPENING);

        Integer names = jdbc.queryForObject(
                "SELECT count(*) FROM positions p JOIN openings o ON o.fen = p.fen WHERE p.id = ?",
                Integer.class, position);

        assertThat(names).isZero();
    }

    // --- the table's rules ---

    @Test
    void storesEachOpeningPositionOnlyOnce() {
        assertThatThrownBy(() -> data.insertOpening("D02", "Another name", "1. d4 d5 2. Nf3", QUEENS_PAWN_WITH_NF3))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void allowsOneNameForSeveralPositions() {
        // Lichess lists extra move orders for some openings under the same name.
        data.insertOpening("A00", "Test Opening", "1. a3 a6 2. h3 h6", NOT_AN_OPENING);

        Integer najdorfRows = jdbc.queryForObject(
                "SELECT count(*) FROM openings WHERE name = 'Sicilian Defense: Najdorf Variation'", Integer.class);

        assertThat(najdorfRows).isGreaterThan(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"F00", "B9", "b90", "B900", "90"})
    void refusesAnEcoCodeThatIsNotALetterAToEAndTwoDigits(String eco) {
        assertThatThrownBy(() -> data.insertOpening(eco, "Test Opening", "1. a3", NOT_AN_OPENING))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesTextThatIsNotAPosition() {
        assertThatThrownBy(() -> data.insertOpening("A00", "Test Opening", "1. a3", "not a position"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAnEmptyName() {
        assertThatThrownBy(() -> data.insertOpening("A00", "", "1. a3", NOT_AN_OPENING))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
