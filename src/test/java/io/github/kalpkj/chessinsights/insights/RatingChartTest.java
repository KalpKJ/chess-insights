package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The geometry of one rating chart. Plain unit tests: numbers in, positions out. */
class RatingChartTest {

    private static final List<RatingPoint> POINTS = List.of(
            point("2025-03-01", 1180),
            point("2025-09-01", 1530),
            point("2026-02-01", 1400));

    private final RatingChart chart = RatingChart.of("blitz", POINTS);

    @Test
    void ticksAreRoundNumbersThatCoverEveryRating() {
        List<Integer> ticks = chart.yTicks().stream().map(RatingChart.YTick::rating).toList();

        assertThat(ticks).hasSizeBetween(3, 7);
        assertThat(ticks.get(0)).isLessThanOrEqualTo(1180);
        assertThat(ticks.get(ticks.size() - 1)).isGreaterThanOrEqualTo(1530);
        int step = ticks.get(1) - ticks.get(0);
        assertThat(step).isIn(10, 20, 25, 50, 100, 200, 250, 500);
        assertThat(ticks).allSatisfy(tick -> assertThat(tick % step).isZero());
    }

    @Test
    void drawsAHigherRatingHigherUp() {
        // SVG's y grows downwards, so higher up means a smaller y.
        assertThat(chart.dots().get(1).y()).isLessThan(chart.dots().get(0).y());
    }

    @Test
    void drawsTheFirstDayAtTheLeftAndTheLastAtTheRightOfThePlot() {
        assertThat(chart.dots().get(0).x()).isCloseTo(RatingChart.LEFT, within(0.01));
        assertThat(chart.dots().get(2).x()).isCloseTo(RatingChart.WIDTH - RatingChart.RIGHT, within(0.01));
    }

    @Test
    void marksTheStartOfEachNewYear() {
        assertThat(chart.xTicks()).extracting(RatingChart.XTick::label).containsExactly("2026");
    }

    @Test
    void marksTheLatestDay() {
        assertThat(chart.latest().rating()).isEqualTo(1400);
        assertThat(chart.latest()).isEqualTo(chart.dots().get(2));
    }

    @Test
    void drawsASingleDayInTheMiddleWithoutDividingByZero() {
        RatingChart one = RatingChart.of("bullet", List.of(point("2026-11-14", 900)));

        assertThat(one.dots().get(0).x()).isCloseTo(
                (RatingChart.LEFT + RatingChart.WIDTH - RatingChart.RIGHT) / 2.0, within(0.01));
        assertThat(one.yTicks()).isNotEmpty();
        assertThat(one.dots().get(0).y()).isBetween((double) RatingChart.TOP,
                (double) RatingChart.HEIGHT - RatingChart.BOTTOM);
    }

    private static RatingPoint point(String day, int rating) {
        return new RatingPoint("blitz", LocalDate.parse(day), rating);
    }
}
