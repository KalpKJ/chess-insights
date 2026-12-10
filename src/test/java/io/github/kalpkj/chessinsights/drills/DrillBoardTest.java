package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The clickable board: which squares are buttons, and what each one asks for. */
class DrillBoardTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";
    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";
    // White to move, a pawn on e7 about to queen.
    private static final String PAWN_ON_E7 = "8/4P1k1/8/8/8/8/8/4K3 w - -";

    @Test
    void firstOffersOnlyThePlayersOwnPieces() {
        DrillBoard board = DrillBoard.choosing(START, "white", null);

        assertThat(board.cell("e2").action()).isEqualTo("e2");
        assertThat(board.cell("g1").action()).isEqualTo("g1");
        assertThat(board.cell("e4").action()).isNull();   // empty
        assertThat(board.cell("e7").action()).isNull();   // the other side's
        assertThat(board.selected()).isNull();
    }

    @Test
    void labelsEverySquareWithItsNameAndWhatsOnIt() {
        DrillBoard board = DrillBoard.choosing(START, "white", null);

        assertThat(board.cell("e2").label()).isEqualTo("e2, white pawn");
        assertThat(board.cell("e4").label()).isEqualTo("e4, empty");
        assertThat(board.cells()).hasSize(64);
    }

    @Test
    void thenOffersEverySquareAsTheChosenPiecesDestination() {
        DrillBoard board = DrillBoard.choosing(START, "white", "g1");

        assertThat(board.cell("f3").action()).isEqualTo("g1f3");
        assertThat(board.cell("e7").action()).isEqualTo("g1e7");  // illegal, but the page says so
        assertThat(board.cell("e2").action()).isEqualTo("e2");    // another piece of mine: choose it instead
        assertThat(board.cell("g1").action()).isEmpty();          // the chosen piece: put it back
        assertThat(board.cell("g1").selected()).isTrue();
        assertThat(board.selected()).isEqualTo("knight on g1");
    }

    @Test
    void ignoresAChoiceThatIsntOneOfThePlayersPieces() {
        assertThat(DrillBoard.choosing(START, "white", "e7").selected()).isNull();
        assertThat(DrillBoard.choosing(START, "white", "e4").selected()).isNull();
        assertThat(DrillBoard.choosing(START, "white", "zz").selected()).isNull();
    }

    @Test
    void facesThePlayer() {
        DrillBoard black = DrillBoard.choosing(AFTER_E4, "black", null);

        assertThat(black.cells().get(0).name()).isEqualTo("h1");
        assertThat(black.cell("e7").action()).isEqualTo("e7");
        assertThat(black.cell("e4").action()).isNull();
    }

    @Test
    void makesAPawnReachingTheLastRankAQueen() {
        DrillBoard board = DrillBoard.choosing(PAWN_ON_E7, "white", "e7");

        assertThat(board.cell("e8").action()).isEqualTo("e7e8q");
        assertThat(board.cell("e6").action()).isEqualTo("e7e6");
    }

    @Test
    void showsAnAnswerAfterTheMoveWithNoButtonsAndTheMoveMarked() {
        DrillBoard board = DrillBoard.answered(START, "white", "g1f3");

        assertThat(board.cells()).allSatisfy(cell -> assertThat(cell.action()).isNull());
        assertThat(board.cell("g1").piece()).isNull();
        assertThat(board.cell("f3").piece()).isEqualTo("wN");
        assertThat(board.cell("g1").marked()).isTrue();
        assertThat(board.cell("f3").marked()).isTrue();
        assertThat(board.cell("e2").marked()).isFalse();
    }

    @Test
    void givesTheScriptedBoardThePositionAndWhereEachPieceCanGo() {
        DrillBoard board = DrillBoard.choosing(START, "white", null);

        assertThat(board.fen()).isEqualTo(START);
        assertThat(board.legalJson()).startsWith("{").contains("\"g1\":[\"f3\",\"h3\"]");
    }

    @Test
    void givesTheScriptedBoardThePositionAfterAnAnswer() {
        DrillBoard board = DrillBoard.answered(START, "white", "g1f3");

        assertThat(board.fen()).startsWith("rnbqkbnr/pppppppp/8/8/8/5N2/PPPPPPPP/RNBQKB1R b");
        assertThat(board.legalJson()).isEqualTo("{}");
    }
}
