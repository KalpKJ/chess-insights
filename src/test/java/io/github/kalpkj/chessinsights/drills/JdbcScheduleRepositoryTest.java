package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.insights.Streak;
import io.github.kalpkj.chessinsights.testsupport.TestData;

/** Card schedules and answers (V21), against the real test database. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcScheduleRepositoryTest {

    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-10");

    @Autowired
    private JdbcTemplate jdbc;

    private ScheduleRepository schedule;
    private long cheap;
    private long costly;
    private long bobs;

    @BeforeEach
    void aliceHasTwoNewCardsAndBobOne() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        jdbc.update("DELETE FROM positions");
        TestData data = new TestData(jdbc);
        schedule = new JdbcScheduleRepository(jdbc);
        CardRepository cards = new JdbcCardRepository(jdbc);
        long alice = data.insertPlayer("Alice_Test");
        long bob = data.insertPlayer("bob_test");
        long a = data.insertPosition("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -");
        long b = data.insertPosition("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -");
        cards.add(alice, "black", a, 1.5, NOON);
        cards.add(alice, "white", b, 4.0, NOON);
        cards.add(bob, "white", b, 9.0, NOON);
        cheap = id(alice, a);
        costly = id(alice, b);
        bobs = id(bob, b);
    }

    @Test
    void introducesTheMostCostlyNewCardsDueToday() {
        assertThat(schedule.introduce("alice_test", TODAY, 1)).isEqualTo(1);

        assertThat(schedule.box(costly)).isEqualTo(1);
        assertThat(schedule.box(cheap)).isNull();
        assertThat(schedule.box(bobs)).isNull();
        assertThat(schedule.introducedOn("Alice_Test", TODAY)).isEqualTo(1);
        assertThat(schedule.due("Alice_Test", TODAY)).extracting(DueCard::id).containsExactly(costly);
    }

    @Test
    void listsWhatsDueMostCostlyFirstAndNothingLater() {
        schedule.introduce("Alice_Test", TODAY, 2);
        schedule.saveAnswer(cheap, "e7e5", true, NOON, 2, TODAY.minusDays(1));
        schedule.saveAnswer(costly, "g1f3", true, NOON, 2, TODAY.plusDays(2));

        assertThat(schedule.due("Alice_Test", TODAY)).extracting(DueCard::id).containsExactly(cheap);
        assertThat(schedule.due("Alice_Test", TODAY.plusDays(2))).extracting(DueCard::id).containsExactly(costly, cheap);
    }

    @Test
    void savesEachAnswerAndTheCardsNewSchedule() {
        schedule.saveAnswer(costly, "g1f3", false, NOON, 1, TODAY.plusDays(1));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM drill_answers WHERE card_id = ? AND NOT right_answer",
                Integer.class, costly)).isEqualTo(1);
        assertThat(schedule.box(costly)).isEqualTo(1);
        assertThat(schedule.due("Alice_Test", TODAY.plusDays(1))).extracting(DueCard::id).containsExactly(costly);
    }

    @Test
    void keepsBoxesOneToSix() {
        assertThatThrownBy(() -> jdbc.update("UPDATE drill_cards SET box = 7, due_on = ? WHERE id = ?", TODAY, costly))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- the streak (#31): days with at least one answer, gaps and islands ---

    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void countsDaysInARowUpToToday() {
        answerOn("2026-12-08T10:00:00Z", "2026-12-09T10:00:00Z", "2026-12-10T10:00:00Z", "2026-12-10T11:00:00Z");

        assertThat(schedule.streak("Alice_Test", TODAY, UTC)).isEqualTo(new Streak(3, 3));
    }

    @Test
    void stillCountsUpToYesterdayBeforePractisingToday() {
        answerOn("2026-12-08T10:00:00Z", "2026-12-09T10:00:00Z");

        assertThat(schedule.streak("Alice_Test", TODAY, UTC)).isEqualTo(new Streak(2, 2));
    }

    @Test
    void startsAgainAfterAMissedDayButRemembersTheLongest() {
        answerOn("2026-12-01T10:00:00Z", "2026-12-02T10:00:00Z", "2026-12-03T10:00:00Z", "2026-12-10T10:00:00Z");

        assertThat(schedule.streak("Alice_Test", TODAY, UTC)).isEqualTo(new Streak(1, 3));
        assertThat(schedule.streak("Alice_Test", TODAY.plusDays(2), UTC)).isEqualTo(new Streak(0, 3));
    }

    @Test
    void countsLocalDays() {
        // 03:00 UTC on the 10th is the evening of the 9th in Chicago.
        answerOn("2026-12-10T03:00:00Z", "2026-12-10T18:00:00Z");

        assertThat(schedule.streak("Alice_Test", TODAY, ZoneId.of("America/Chicago"))).isEqualTo(new Streak(2, 2));
        assertThat(schedule.streak("Alice_Test", TODAY, UTC)).isEqualTo(new Streak(1, 1));
    }

    @Test
    void hasNoStreakWithoutAnswersAndCountsOnlyThePlayersOwn() {
        jdbc.update("INSERT INTO drill_answers (card_id, uci, right_answer, answered_at) VALUES (?, 'e2e4', true, now())", bobs);

        assertThat(schedule.streak("Alice_Test", TODAY, UTC)).isEqualTo(new Streak(0, 0));
    }

    private void answerOn(String... instants) {
        for (String at : instants) {
            schedule.saveAnswer(costly, "g1f3", true, Instant.parse(at), 2, TODAY.plusDays(2));
        }
    }

    private long id(long player, long position) {
        return jdbc.queryForObject("SELECT id FROM drill_cards WHERE player_id = ? AND position_id = ?",
                Long.class, player, position);
    }
}
