package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Whole-number percentages that always add up to 100. Plain unit tests. */
class PercentagesTest {

    @ParameterizedTest(name = "{0}, {1}, {2} -> {3}%, {4}%, {5}%")
    @CsvSource({
            "1, 1, 0,   50, 50, 0",
            "2, 1, 0,   67, 33, 0",
            "1, 1, 1,   34, 33, 33",   // a third each: 33 + 33 + 33 is 99, so one gets the spare point
            "1, 2, 4,   14, 29, 57",
            "0, 0, 5,    0,  0, 100",
    })
    void splitsCountsIntoWholePercentages(int wins, int draws, int losses, int win, int draw, int loss) {
        assertThat(Percentages.of(wins, draws, losses)).containsExactly(win, draw, loss);
    }

    @Test
    void alwaysAddUpTo100() {
        // Every mix of up to 30 wins, draws and losses: 29,790 cases.
        IntStream.rangeClosed(0, 30).forEach(wins ->
                IntStream.rangeClosed(0, 30).forEach(draws ->
                        IntStream.rangeClosed(0, 30).forEach(losses -> {
                            if (wins + draws + losses > 0) {
                                assertThat(IntStream.of(Percentages.of(wins, draws, losses)).sum())
                                        .as("%d, %d, %d", wins, draws, losses).isEqualTo(100);
                            }
                        })));
    }
}
