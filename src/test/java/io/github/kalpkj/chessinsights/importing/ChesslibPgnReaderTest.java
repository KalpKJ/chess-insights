package io.github.kalpkj.chessinsights.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * Unit tests for reading a game's PGN into its moves and positions.
 * Plain Java: no Spring, no database.
 */
class ChesslibPgnReaderTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";
    private static final String QUEENS_PAWN_WITH_NF3 = "rnbqkbnr/ppp1pppp/8/3p4/3P4/5N2/PPP1PPPP/RNBQKB1R b KQkq -";

    // The same rules as the database: the chess_fen domain and the moves table.
    private static final String FEN_RULE =
            "^([pnbrqkPNBRQK1-8]{1,8}/){7}[pnbrqkPNBRQK1-8]{1,8} [wb] (-|[KQkq]{1,4}) (-|[a-h][36])$";
    private static final String UCI_RULE = "^[a-h][1-8][a-h][1-8][qrbn]?$";
    private static final String SAN_RULE =
            "^(O-O(-O)?|[KQRBN][a-h]?[1-8]?x?[a-h][1-8]|([a-h]x)?[a-h][1-8](=[QRBN])?)[+#]?$";

    private final PgnReader reader = new ChesslibPgnReader();

    // --- reading moves ---

    @Test
    void readsEveryMoveInOrder() {
        List<PlayedMove> moves = reader.movesOf("1. e4 e5 2. Nf3 Nc6 *");

        assertThat(moves).extracting(PlayedMove::ply).containsExactly(1, 2, 3, 4);
        assertThat(moves).extracting(PlayedMove::san).containsExactly("e4", "e5", "Nf3", "Nc6");
        assertThat(moves).extracting(PlayedMove::uci).containsExactly("e2e4", "e7e5", "g1f3", "b8c6");
    }

    @Test
    void linksEachMoveToThePositionsBeforeAndAfterIt() {
        List<PlayedMove> moves = reader.movesOf("1. e4 e5 2. Nf3 Nc6 *");

        assertThat(moves.get(0).fenBefore()).isEqualTo(START);
        for (int i = 1; i < moves.size(); i++) {
            assertThat(moves.get(i).fenBefore()).isEqualTo(moves.get(i - 1).fenAfter());
        }
    }

    @Test
    void readsAChessComGameWithHeadersAndClockComments() {
        String pgn = """
                [Event "Live Chess"]
                [Site "Chess.com"]
                [White "alice_test"]
                [Black "bob_test"]
                [Result "1-0"]
                [TimeControl "180+2"]

                1. e4 {[%clk 0:03:01.9]} 1... e5 {[%clk 0:03:00.8]} 2. Qh5 {[%clk 0:03:02.2]} 2... Nc6 {[%clk 0:02:59.1]}
                3. Bc4 {[%clk 0:03:03.5]} 3... Nf6 {[%clk 0:02:57.0]} 4. Qxf7# {[%clk 0:03:04.0]} 1-0
                """;

        List<PlayedMove> moves = reader.movesOf(pgn);

        assertThat(moves).extracting(PlayedMove::san)
                .containsExactly("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#");
    }

    @Test
    void readsAGameWithNoMoves() {
        assertThat(reader.movesOf("[Event \"Live Chess\"]\n\n*")).isEmpty();
    }

    // --- positions, in the database's format ---

    @Test
    void writesEveryPositionWithoutMoveCounters() {
        List<PlayedMove> moves = reader.movesOf("1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 *");

        assertThat(moves).allSatisfy(m -> {
            assertThat(m.fenBefore()).matches(FEN_RULE);
            assertThat(m.fenAfter()).matches(FEN_RULE);
        });
    }

    @Test
    void writesNoEnPassantSquareWhenNoCaptureIsPossible() {
        // After 1.e4 no black pawn can take on e3, so the square isn't written.
        List<PlayedMove> moves = reader.movesOf("1. e4 *");

        assertThat(moves.get(0).fenAfter()).isEqualTo("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -");
    }

    @Test
    void writesTheEnPassantSquareWhenACaptureIsPossible() {
        // After 1.e4 a6 2.e5 d5, White's e5 pawn can take on d6 en passant.
        List<PlayedMove> moves = reader.movesOf("1. e4 a6 2. e5 d5 *");

        assertThat(moves.get(3).fenAfter()).endsWith(" w KQkq d6");
    }

    @Test
    void givesBothMoveOrdersOfATranspositionTheSamePosition() {
        // 2.d4 is a two-square pawn move; if its en passant square were
        // written, the two move orders would give different text.
        String viaKnight = last(reader.movesOf("1. Nf3 d5 2. d4 *")).fenAfter();
        String viaPawn = last(reader.movesOf("1. d4 d5 2. Nf3 *")).fenAfter();

        assertThat(viaKnight).isEqualTo(QUEENS_PAWN_WITH_NF3).isEqualTo(viaPawn);
    }

    // --- moves, in the database's format ---

    @Test
    void writesCastlingPromotionCheckAndMateTheWayTheDatabaseExpects() {
        List<PlayedMove> moves = reader.movesOf(
                "1. e4 d5 2. exd5 c6 3. dxc6 Nf6 4. cxb7 Bd7 5. bxa8=Q Qc7 6. Nf3 Kd8 7. Bc4 e6 8. O-O Bc5 *");
        List<PlayedMove> mate = reader.movesOf("1. f3 e5 2. g4 Qh4# 0-1");

        assertThat(moves).extracting(PlayedMove::san).contains("bxa8=Q", "O-O");
        assertThat(moves).extracting(PlayedMove::uci).contains("b7a8q", "e1g1");
        assertThat(last(mate).san()).isEqualTo("Qh4#");
        assertThat(moves).allSatisfy(m -> {
            assertThat(m.san()).matches(SAN_RULE);
            assertThat(m.uci()).matches(UCI_RULE);
        });
    }

    // --- games that can't be read ---

    @Test
    void refusesAnIllegalMove() {
        assertThatThrownBy(() -> reader.movesOf("1. e4 e5 2. Ke3 *"))
                .isInstanceOf(UnreadablePgnException.class)
                .hasMessageContaining("Ke3");
    }

    @Test
    void refusesTextThatIsNotAGame() {
        assertThatThrownBy(() -> reader.movesOf("hello world"))
                .isInstanceOf(UnreadablePgnException.class);
    }

    @Test
    void refusesAGameThatStartsFromACustomPosition() {
        // Variants such as Chess960 start elsewhere; the import skips them anyway.
        String pgn = """
                [SetUp "1"]
                [FEN "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"]

                1. e4 *
                """;

        assertThatThrownBy(() -> reader.movesOf(pgn))
                .isInstanceOf(UnreadablePgnException.class)
                .hasMessageContaining("starting position");
    }

    private static PlayedMove last(List<PlayedMove> moves) {
        return moves.get(moves.size() - 1);
    }
}
