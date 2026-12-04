package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** One row of results: its score. Plain unit tests. */
class ResultRowTest {

    @Test
    void scoresAWinAsOneAndADrawAsAHalf() {
        // 3 wins, 2 draws, 5 losses: (3 + 1) / 10 = 40%.
        ResultRow row = new ResultRow("white", "blitz", 10, 3, 2, 5);

        assertThat(row.score()).isCloseTo(40.0, within(0.001));
    }

    @Test
    void callsFewerThanTwentyGamesFew() {
        assertThat(new ResultRow("white", "blitz", 19, 10, 0, 9).fewGames()).isTrue();
        assertThat(new ResultRow("white", "blitz", 20, 10, 0, 10).fewGames()).isFalse();
    }

    @Test
    void givesEachOutcomesShareInWholePercentages() {
        ResultRow row = new ResultRow("black", "rapid", 3, 1, 1, 1);

        assertThat(row.percentages()).containsExactly(34, 33, 33);
    }
}
