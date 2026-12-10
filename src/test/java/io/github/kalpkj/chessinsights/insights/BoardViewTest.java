package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Where every square and piece of a board goes, in SVG units. Plain unit tests. */
class BoardViewTest {

    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";

    @Test
    void drawsSixtyFourSquaresAndThePiecesOnThem() {
        BoardView board = BoardView.of(Line.START, true, null);

        assertThat(board.squares()).hasSize(64);
        assertThat(board.squares()).filteredOn(s -> s.piece() != null).hasSize(32);
    }

    @Test
    void putsA8TopLeftWithWhiteAtTheBottom() {
        BoardView.Square a8 = BoardView.of(Line.START, true, null).squares().get(0);

        assertThat(a8.name()).isEqualTo("a8");
        assertThat(a8.x()).isZero();
        assertThat(a8.y()).isZero();
        assertThat(a8.piece()).isEqualTo("bR"); // the image file: colour, then piece
        assertThat(a8.whitePiece()).isFalse();
        assertThat(a8.light()).isTrue();  // a8 is a light square
    }

    @Test
    void putsH1TopLeftWithBlackAtTheBottom() {
        BoardView.Square first = BoardView.of(Line.START, false, null).squares().get(0);

        assertThat(first.name()).isEqualTo("h1");
        assertThat(first.piece()).isEqualTo("wR");
        assertThat(first.whitePiece()).isTrue();
    }

    @Test
    void marksTheSquaresOfTheLastMove() {
        BoardView board = BoardView.of(AFTER_E4, true, "e2e4");

        assertThat(board.squares()).filteredOn(BoardView.Square::lastMove)
                .extracting(BoardView.Square::name).containsExactlyInAnyOrder("e2", "e4");
        assertThat(board.square("e4").piece()).isEqualTo("wP");
        assertThat(board.square("e4").whitePiece()).isTrue();
        assertThat(board.square("e2").piece()).isNull();
    }

    @Test
    void labelsTheFilesAndRanksForTheWayTheBoardFaces() {
        assertThat(BoardView.of(Line.START, true, null).files()).containsExactly("a", "b", "c", "d", "e", "f", "g", "h");
        assertThat(BoardView.of(Line.START, false, null).files()).containsExactly("h", "g", "f", "e", "d", "c", "b", "a");
        assertThat(BoardView.of(Line.START, true, null).ranks()).containsExactly("8", "7", "6", "5", "4", "3", "2", "1");
    }

    @Test
    void namesEveryKindOfPieceByItsImage() {
        BoardView board = BoardView.of(Line.START, true, null);

        assertThat(board.squares()).extracting(BoardView.Square::piece).filteredOn(p -> p != null)
                .containsOnly("wK", "wQ", "wR", "wB", "wN", "wP", "bK", "bQ", "bR", "bB", "bN", "bP");
        assertThat(board.square("d1").piece()).isEqualTo("wQ");
        assertThat(board.square("e8").piece()).isEqualTo("bK");
        assertThat(board.square("g8").piece()).isEqualTo("bN");
    }

    @Test
    void writesTheRanksDownTheLeftEdgeAndTheFilesAlongTheBottomInsideTheSquares() {
        BoardView board = BoardView.of(Line.START, true, null);

        assertThat(board.square("a8").rankLabel()).isEqualTo("8");
        assertThat(board.square("a1").rankLabel()).isEqualTo("1");
        assertThat(board.square("a1").fileLabel()).isEqualTo("a");
        assertThat(board.square("h1").fileLabel()).isEqualTo("h");
        assertThat(board.square("h1").rankLabel()).isNull();
        assertThat(board.square("e4").rankLabel()).isNull();
        assertThat(board.square("e4").fileLabel()).isNull();
    }

    @Test
    void movesTheLabelsToTheEdgesWhenTheBoardIsFlipped() {
        BoardView board = BoardView.of(Line.START, false, null);

        assertThat(board.square("h1").rankLabel()).isEqualTo("1");  // top left, seen from Black
        assertThat(board.square("h8").fileLabel()).isEqualTo("h");  // bottom left
        assertThat(board.square("a8").fileLabel()).isEqualTo("a");  // bottom right
        assertThat(board.square("a1").rankLabel()).isNull();
    }

    @Test
    void namesEachPieceInWordsForScreenReaders() {
        BoardView board = BoardView.of(Line.START, true, null);

        assertThat(board.square("e2").pieceName()).isEqualTo("white pawn");
        assertThat(board.square("g8").pieceName()).isEqualTo("black knight");
        assertThat(board.square("e4").pieceName()).isNull();
    }
}
