package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** A line of moves from the start: its labels and the addresses it links to. Plain unit tests. */
class LineTest {

    private static final TreeStep E4 = new TreeStep(1, "e4", "e2e4");
    private static final TreeStep E5 = new TreeStep(2, "e5", "e7e5");
    private static final TreeStep NF3 = new TreeStep(3, "Nf3", "g1f3");

    private static final Line AFTER_NF3 = new Line(7, "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq -",
            "King's Knight Opening", List.of(E4, E5, NF3));

    @Test
    void numbersWhitesMovesOnly() {
        assertThat(List.of(E4, E5, NF3)).extracting(TreeStep::label).containsExactly("1. e4", "e5", "2. Nf3");
    }

    @Test
    void readsWhoseTurnItIsFromThePosition() {
        assertThat(AFTER_NF3.whiteToMove()).isFalse();
        assertThat(new Line(1, Line.START, null, List.of()).whiteToMove()).isTrue();
    }

    @Test
    void givesTheMovesUpToAStepForItsLink() {
        assertThat(AFTER_NF3.movesThrough(E5)).isEqualTo("e2e4,e7e5");
    }

    @Test
    void givesTheMovesThenOneMoreForTheNextPositionsLink() {
        assertThat(AFTER_NF3.movesThen("b8c6")).isEqualTo("e2e4,e7e5,g1f3,b8c6");
        assertThat(new Line(1, Line.START, null, List.of()).movesThen("e2e4")).isEqualTo("e2e4");
    }

    @Test
    void scoresAMoveFromThePlayersSide() {
        TreeMove move = new TreeMove("e4", "e2e4", 4, 2, 1, 1);

        assertThat(move.score()).isEqualTo(62.5);
        assertThat(move.percentages()).containsExactly(50, 25, 25);
    }
}
