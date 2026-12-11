package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

/** The Leitner rules (#30), with a fixed clock and cards in memory. */
class DrillSchedulerTest {

    // 15:00 in Chicago on 10 December: still the 10th there, as in UTC.
    private static final Instant AFTERNOON = Instant.parse("2026-12-10T21:00:00Z");
    private static final ZoneId CHICAGO = ZoneId.of("America/Chicago");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-10");

    private final FakeScheduleRepository cards = new FakeScheduleRepository();

    private DrillScheduler at(Instant now) {
        return new DrillScheduler(cards, Clock.fixed(now, CHICAGO), CHICAGO);
    }

    @Test
    void comesBackAfterOneTwoFourEightSixteenAndThirtyTwoDays() {
        assertThat(DrillScheduler.intervalDays(1)).isEqualTo(1);
        assertThat(DrillScheduler.intervalDays(2)).isEqualTo(2);
        assertThat(DrillScheduler.intervalDays(5)).isEqualTo(16);
        assertThat(DrillScheduler.intervalDays(6)).isEqualTo(32);
    }

    @Test
    void aRightAnswerMovesTheCardUpOneBox() {
        cards.card(7, 4.0, 2, TODAY);

        at(AFTERNOON).answer(7, "g1f3", true);

        assertThat(cards.cards.get(7L).box).isEqualTo(3);
        assertThat(cards.cards.get(7L).due).isEqualTo(TODAY.plusDays(4));
    }

    @Test
    void aMissSendsItBackToBoxOneForTomorrow() {
        cards.card(7, 4.0, 5, TODAY);

        at(AFTERNOON).answer(7, "a2a3", false);

        assertThat(cards.cards.get(7L).box).isEqualTo(1);
        assertThat(cards.cards.get(7L).due).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void theTopBoxStaysTheTopBox() {
        cards.card(7, 4.0, 6, TODAY);

        at(AFTERNOON).answer(7, "g1f3", true);

        assertThat(cards.cards.get(7L).box).isEqualTo(6);
        assertThat(cards.cards.get(7L).due).isEqualTo(TODAY.plusDays(32));
    }

    @Test
    void aCardAnsweredBeforeItWasIntroducedStartsFromBoxOne() {
        cards.card(7, 4.0, null, null);

        at(AFTERNOON).answer(7, "g1f3", true);

        assertThat(cards.cards.get(7L).box).isEqualTo(2);
    }

    @Test
    void savesEveryAnswerWithItsTimeAndWhetherItWasRight() {
        cards.card(7, 4.0, 1, TODAY);

        at(AFTERNOON).answer(7, "g1f3", true);
        at(AFTERNOON).answer(7, "a2a3", false);

        assertThat(cards.answers).containsExactly(
                "7 g1f3 right 2026-12-10T21:00:00Z", "7 a2a3 wrong 2026-12-10T21:00:00Z");
    }

    @Test
    void introducesAtMostTenNewCardsADayMostCostlyFirst() {
        for (long id = 1; id <= 15; id++) {
            cards.card(id, id, null, null);  // card 15 costs most
        }

        assertThat(at(AFTERNOON).dueToday("alice")).hasSize(10).first().extracting(DueCard::id).isEqualTo(15L);
        assertThat(at(AFTERNOON).dueToday("alice")).hasSize(10);  // no more the same day

        assertThat(at(AFTERNOON.plusSeconds(86_400)).dueToday("alice")).hasSize(15);
    }

    @Test
    void countsDaysInTheLocalTimeZone() {
        // 03:00 UTC on the 11th is still the evening of the 10th in Chicago.
        cards.card(7, 4.0, 1, LocalDate.parse("2026-12-11"));

        assertThat(at(Instant.parse("2026-12-11T03:00:00Z")).dueToday("alice")).isEmpty();
        assertThat(at(Instant.parse("2026-12-11T07:00:00Z")).dueToday("alice")).hasSize(1);
    }

    @Test
    void countsWhatsDue() {
        cards.card(7, 4.0, 1, TODAY).card(8, 2.0, 3, TODAY.plusDays(3));

        assertThat(at(AFTERNOON).countDueToday("alice")).isEqualTo(1);
    }

    @Test
    void asksForTheStreakUpToTodayInTheLocalTimeZone() {
        cards.streak = new io.github.kalpkj.chessinsights.insights.Streak(3, 5);

        assertThat(at(Instant.parse("2026-12-11T03:00:00Z")).streak("alice"))
                .isEqualTo(new io.github.kalpkj.chessinsights.insights.Streak(3, 5));
        assertThat(cards.streakAsked).isEqualTo("alice 2026-12-10 America/Chicago");
    }
}
