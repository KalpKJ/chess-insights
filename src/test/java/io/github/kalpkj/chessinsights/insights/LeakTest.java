package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

/** A leak's score, drop and cost. Plain unit tests. */
class LeakTest {

    // 20 games, 6 points; usually 50%.
    private static final Leak LEAK = new Leak("white", new Line(3, Line.START, null, List.of()), 20, 6.0, 0.5, null, 42);

    @Test
    void callsFewerThanTwentyGamesFewLikeEveryOtherScore() {
        Line start = new Line(3, Line.START, null, java.util.List.of());

        assertThat(new Leak("white", start, Tally.FEW_GAMES - 1, 1.0, 0.5, null, 42).fewGames()).isTrue();
        assertThat(new Leak("white", start, Tally.FEW_GAMES, 1.0, 0.5, null, 42).fewGames()).isFalse();
    }

    @Test
    void scoresAsAPercentage() {
        assertThat(LEAK.score()).isCloseTo(30.0, within(0.001));
        assertThat(LEAK.overallScore()).isCloseTo(50.0, within(0.001));
    }

    @Test
    void dropsByTheDifferenceInPercentagePoints() {
        assertThat(LEAK.drop()).isCloseTo(20.0, within(0.001));
    }

    @Test
    void costsThePointsLostAgainstTheUsualScore() {
        // At 50%, 20 games would have scored 10 points; these scored 6.
        assertThat(LEAK.cost()).isCloseTo(4.0, within(0.001));
    }
}
