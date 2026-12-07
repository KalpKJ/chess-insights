package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

/** A small rating trend for the dashboard: where its line goes, and what it says. Plain unit tests. */
class SparklineTest {

    private static final List<RatingPoint> THREE_DAYS = List.of(
            new RatingPoint("blitz", LocalDate.of(2026, 11, 1), 1500),
            new RatingPoint("blitz", LocalDate.of(2026, 11, 2), 1540),
            new RatingPoint("blitz", LocalDate.of(2026, 11, 3), 1520));

    @Test
    void runsFromTheFirstDayOnTheLeftToTheLastOnTheRightHighestAtTheTop() {
        // 160 × 40, with 2 units of room on every side for the line's width.
        assertThat(Sparkline.of("blitz", THREE_DAYS).points()).isEqualTo("2.0,38.0 80.0,2.0 158.0,20.0");
    }

    @Test
    void drawsAFlatLineAcrossTheMiddleWhenTheRatingNeverChanged() {
        Sparkline flat = Sparkline.of("blitz", List.of(
                new RatingPoint("blitz", LocalDate.of(2026, 11, 1), 1500),
                new RatingPoint("blitz", LocalDate.of(2026, 11, 3), 1500)));

        assertThat(flat.points()).isEqualTo("2.0,20.0 158.0,20.0");
    }

    @Test
    void drawsOneDayAsAShortLevelLineInTheMiddle() {
        Sparkline one = Sparkline.of("blitz", THREE_DAYS.subList(0, 1));

        assertThat(one.points()).isEqualTo("70.0,20.0 90.0,20.0");
    }

    @Test
    void saysWhereTheRatingStartedAndEnded() {
        Sparkline line = Sparkline.of("blitz", THREE_DAYS);

        assertThat(line.first()).isEqualTo(1500);
        assertThat(line.last()).isEqualTo(1520);
        assertThat(line.change()).isEqualTo(20);
        assertThat(line.describe()).isEqualTo("Blitz: from 1,500 to 1,520, up 20");
    }

    @Test
    void saysDownOrUnchangedToo() {
        assertThat(Sparkline.of("rapid", List.of(
                new RatingPoint("rapid", LocalDate.of(2026, 11, 1), 1610),
                new RatingPoint("rapid", LocalDate.of(2026, 11, 2), 1590))).describe())
                .isEqualTo("Rapid: from 1,610 to 1,590, down 20");
        assertThat(Sparkline.of("rapid", THREE_DAYS.subList(0, 1)).describe())
                .isEqualTo("Rapid: 1,500, unchanged");
    }
}
