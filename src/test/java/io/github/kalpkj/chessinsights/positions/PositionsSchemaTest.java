package io.github.kalpkj.chessinsights.positions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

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
 * Tests the positions, moves and game_moves tables: positions are stored
 * once, each distinct move from a position is stored once, and a game is a
 * numbered list of those moves.
 *
 * Positions are written as FEN without its last two fields (the move
 * counters), so the same position always has the same text, however many
 * moves it took to reach.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PositionsSchemaTest {

    // Real positions, for a real transposition: 1.Nf3 d5 2.d4 and 1.d4 d5 2.Nf3
    // reach the same position by different move orders.
    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";
    private static final String AFTER_NF3 = "rnbqkbnr/pppppppp/8/8/8/5N2/PPPPPPPP/RNBQKB1R b KQkq -";
    private static final String AFTER_NF3_D5 = "rnbqkbnr/ppp1pppp/8/3p4/8/5N2/PPPPPPPP/RNBQKB1R w KQkq -";
    private static final String AFTER_D4 = "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq -";
    private static final String AFTER_D4_D5 = "rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq -";
    private static final String QUEENS_PAWN_WITH_NF3 = "rnbqkbnr/ppp1pppp/8/3p4/3P4/5N2/PPP1PPPP/RNBQKB1R b KQkq -";

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
    }

    // --- positions ---

    @Test
    void storesAPositionOnlyOnce() {
        data.insertPosition(START);

        assertThatThrownBy(() -> data.insertPosition(START)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesAFenThatStillHasItsMoveCounters() {
        // With counters, the same position reached on move 5 and move 9
        // would be two different texts.
        assertThatThrownBy(() -> data.insertPosition(START + " 0 1"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesTextThatIsNotAPosition() {
        assertThatThrownBy(() -> data.insertPosition("the starting position"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- moves ---

    @Test
    void storesTheSameMoveFromAPositionOnlyOnce() {
        long start = data.insertPosition(START);
        long afterNf3 = data.insertPosition(AFTER_NF3);
        data.insertMove(start, afterNf3, "g1f3", "Nf3");

        assertThatThrownBy(() -> data.insertMove(start, afterNf3, "g1f3", "Nf3"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesAMoveThatLeadsBackToTheSamePosition() {
        // Every move changes at least whose turn it is.
        long start = data.insertPosition(START);

        assertThatThrownBy(() -> data.insertMove(start, start, "g1f3", "Nf3"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesAMoveFromAPositionThatDoesNotExist() {
        long afterNf3 = data.insertPosition(AFTER_NF3);

        assertThatThrownBy(() -> data.insertMove(-1, afterNf3, "g1f3", "Nf3"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"e2-e4", "e2", "g1f3x", "i1f3", "e7e8k"})
    void refusesAMalformedUciMove(String uci) {
        long start = data.insertPosition(START);
        long afterNf3 = data.insertPosition(AFTER_NF3);

        assertThatThrownBy(() -> data.insertMove(start, afterNf3, uci, "Nf3"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"e4", "exd5", "e8=Q", "exd8=N+", "Nf3", "Nbd2", "R1e1", "Qh4e1", "Bxf7+",
            "O-O", "O-O-O#", "Kxe2"})
    void acceptsEveryKindOfSanMove(String san) {
        long start = data.insertPosition(START);
        long afterNf3 = data.insertPosition(AFTER_NF3);

        data.insertMove(start, afterNf3, "g1f3", san);
    }

    @ParameterizedTest
    @ValueSource(strings = {"pawn to e4", "Nf9", "e4!!", "0-0", "Pe4", "e8=K"})
    void refusesAMalformedSanMove(String san) {
        long start = data.insertPosition(START);
        long afterNf3 = data.insertPosition(AFTER_NF3);

        assertThatThrownBy(() -> data.insertMove(start, afterNf3, "g1f3", san))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- game_moves ---

    @Test
    void readsAGamesMovesBackInOrder() {
        long game = data.insertGame();
        long start = data.insertPosition(START);
        long afterD4 = data.insertPosition(AFTER_D4);
        long afterD4D5 = data.insertPosition(AFTER_D4_D5);
        long d4 = data.insertMove(start, afterD4, "d2d4", "d4");
        long d5 = data.insertMove(afterD4, afterD4D5, "d7d5", "d5");
        // Saved out of order on purpose.
        data.insertGameMove(game, 2, d5);
        data.insertGameMove(game, 1, d4);

        List<String> moves = jdbc.queryForList("""
                SELECT m.san
                FROM game_moves gm
                JOIN moves m ON m.id = gm.move_id
                WHERE gm.game_id = ?
                ORDER BY gm.ply
                """, String.class, game);

        assertThat(moves).containsExactly("d4", "d5");
    }

    @Test
    void refusesTwoMovesAtTheSamePointInAGame() {
        long game = data.insertGame();
        long start = data.insertPosition(START);
        long d4 = data.insertMove(start, data.insertPosition(AFTER_D4), "d2d4", "d4");
        long nf3 = data.insertMove(start, data.insertPosition(AFTER_NF3), "g1f3", "Nf3");
        data.insertGameMove(game, 1, d4);

        assertThatThrownBy(() -> data.insertGameMove(game, 1, nf3)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesAMoveNumberBelowOne() {
        long game = data.insertGame();
        long d4 = data.insertMove(data.insertPosition(START), data.insertPosition(AFTER_D4), "d2d4", "d4");

        assertThatThrownBy(() -> data.insertGameMove(game, 0, d4))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletesAGamesMovesWithTheGameButKeepsTheSharedMoves() {
        long game = data.insertGame();
        long d4 = data.insertMove(data.insertPosition(START), data.insertPosition(AFTER_D4), "d2d4", "d4");
        data.insertGameMove(game, 1, d4);

        jdbc.update("DELETE FROM games WHERE id = ?", game);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM game_moves", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM moves", Integer.class)).isEqualTo(1);
    }

    // --- why it's designed this way ---

    @Test
    void findsBothGamesThatReachAPositionByDifferentMoveOrders() {
        long start = data.insertPosition(START);
        long afterNf3 = data.insertPosition(AFTER_NF3);
        long afterNf3D5 = data.insertPosition(AFTER_NF3_D5);
        long afterD4 = data.insertPosition(AFTER_D4);
        long afterD4D5 = data.insertPosition(AFTER_D4_D5);
        long target = data.insertPosition(QUEENS_PAWN_WITH_NF3);

        // Game one: 1.Nf3 d5 2.d4
        long gameOne = data.insertGame();
        data.insertGameMove(gameOne, 1, data.insertMove(start, afterNf3, "g1f3", "Nf3"));
        data.insertGameMove(gameOne, 2, data.insertMove(afterNf3, afterNf3D5, "d7d5", "d5"));
        data.insertGameMove(gameOne, 3, data.insertMove(afterNf3D5, target, "d2d4", "d4"));

        // Game two: 1.d4 d5 2.Nf3
        long gameTwo = data.insertGame();
        data.insertGameMove(gameTwo, 1, data.insertMove(start, afterD4, "d2d4", "d4"));
        data.insertGameMove(gameTwo, 2, data.insertMove(afterD4, afterD4D5, "d7d5", "d5"));
        data.insertGameMove(gameTwo, 3, data.insertMove(afterD4D5, target, "g1f3", "Nf3"));

        Integer gamesReachingIt = jdbc.queryForObject("""
                SELECT count(DISTINCT gm.game_id)
                FROM game_moves gm
                JOIN moves m ON m.id = gm.move_id
                WHERE m.to_position_id = ?
                """, Integer.class, target);

        assertThat(gamesReachingIt).isEqualTo(2);
    }
}
