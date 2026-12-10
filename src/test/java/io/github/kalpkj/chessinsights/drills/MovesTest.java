package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MovesTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";

    @Test
    void knowsALegalMove() {
        assertThat(Moves.isLegal(START, "e2e4")).isTrue();
        assertThat(Moves.isLegal(START, "g1f3")).isTrue();
    }

    @Test
    void refusesAnIllegalOrMeaninglessMove() {
        assertThat(Moves.isLegal(START, "e2e5")).isFalse();
        assertThat(Moves.isLegal(START, "e7e5")).isFalse();   // not White's pawn
        assertThat(Moves.isLegal(START, "e4e5")).isFalse();   // no piece there
        assertThat(Moves.isLegal(START, "z9z9")).isFalse();
        assertThat(Moves.isLegal(START, "")).isFalse();
    }

    @Test
    void playsAMove() {
        assertThat(Moves.after(START, "e2e4")).startsWith("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b");
    }

    @Test
    void listsWhereEachPieceCanGo() {
        var targets = Moves.legalTargets(START);

        assertThat(targets.get("g1")).containsExactlyInAnyOrder("f3", "h3");
        assertThat(targets.get("e2")).containsExactlyInAnyOrder("e3", "e4");
        assertThat(targets).doesNotContainKey("e1").hasSize(10);
    }

    @Test
    void listsAPromotionOnce() {
        assertThat(Moves.legalTargets("8/4P1k1/8/8/8/8/8/4K3 w - -").get("e7")).containsExactly("e8");
    }
}
