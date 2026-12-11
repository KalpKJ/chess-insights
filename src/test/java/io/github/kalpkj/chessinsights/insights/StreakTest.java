package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The streak in words, the same on the dashboard and the drills page (#31). */
class StreakTest {

    @Test
    void saysTheCurrentAndLongestStreak() {
        assertThat(new Streak(4, 9).describe()).isEqualTo("4-day practice streak, longest 9 days");
        assertThat(new Streak(1, 1).describe()).isEqualTo("1-day practice streak, longest 1 day");
    }

    @Test
    void encouragesAStartWhenThereIsNone() {
        assertThat(new Streak(0, 0).describe()).isEqualTo("No practice streak yet: answer a card to start one");
        assertThat(new Streak(0, 6).describe()).isEqualTo("No practice streak today: answer a card to start one, longest 6 days");
    }
}
