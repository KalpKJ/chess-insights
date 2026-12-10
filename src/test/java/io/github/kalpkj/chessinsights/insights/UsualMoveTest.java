package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** When the usual move counts as fine and when as a mistake (#29). */
class UsualMoveTest {

    @Test
    void isFineWithinThirtyCentipawnsOfTheBest() {
        assertThat(judged(30).fine()).isTrue();
        assertThat(judged(30).mistake()).isFalse();
    }

    @Test
    void isAMistakeLosingMoreThanThirty() {
        assertThat(judged(31).mistake()).isTrue();
        assertThat(judged(31).fine()).isFalse();
    }

    @Test
    void isNeitherBeforeTheEngineHasJudgedIt() {
        UsualMove unjudged = new UsualMove("Nf3", "g1f3", 12);

        assertThat(unjudged.loss()).isNull();
        assertThat(unjudged.fine()).isFalse();
        assertThat(unjudged.mistake()).isFalse();
    }

    @Test
    void aLeakPositionUsesTheSameRule() {
        assertThat(new LeakPosition(1, "white", 3, "fen", "g1f3", 31).usualMoveIsMistake()).isTrue();
        assertThat(new LeakPosition(1, "white", 3, "fen", "g1f3", 30).usualMoveIsMistake()).isFalse();
        assertThat(new LeakPosition(1, "white", 3, "fen", "g1f3", null).usualMoveIsMistake()).isFalse();
        assertThat(new LeakPosition(1, "white", 3, "fen", null, null).usualMoveIsMistake()).isFalse();
    }

    private static UsualMove judged(int loss) {
        return new UsualMove("Nf3", "g1f3", 12, loss);
    }
}
