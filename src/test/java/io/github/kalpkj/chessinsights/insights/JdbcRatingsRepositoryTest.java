package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The rating queries against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcRatingsRepositoryTest {

    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final ZoneId WINNIPEG = ZoneId.of("America/Winnipeg");

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private RatingsRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcRatingsRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void keepsTheRatingAfterTheLastGameOfEachDay() {
        game("blitz", "2026-11-14T10:00:00Z", 1500);
        game("blitz", "2026-11-14T22:00:00Z", 1512);  // last of the 14th
        game("blitz", "2026-11-14T15:00:00Z", 1490);  // stored out of order on purpose
        game("blitz", "2026-11-15T09:00:00Z", 1520);

        assertThat(repository.dailyRatingsOf("Alice_Test", UTC)).containsExactly(
                new RatingPoint("blitz", LocalDate.parse("2026-11-14"), 1512),
                new RatingPoint("blitz", LocalDate.parse("2026-11-15"), 1520));
    }

    @Test
    void countsDaysInTheGivenTimeZone() {
        // 03:00 UTC on the 15th is still 21:00 on the 14th in Winnipeg.
        game("blitz", "2026-11-14T20:00:00Z", 1500);
        game("blitz", "2026-11-15T03:00:00Z", 1510);

        assertThat(repository.dailyRatingsOf("Alice_Test", WINNIPEG)).containsExactly(
                new RatingPoint("blitz", LocalDate.parse("2026-11-14"), 1510));
        assertThat(repository.dailyRatingsOf("Alice_Test", UTC)).hasSize(2);
    }

    @Test
    void keepsEachTimeControlSeparateFastestFirst() {
        game("rapid", "2026-11-14T10:00:00Z", 1600);
        game("blitz", "2026-11-14T11:00:00Z", 1450);

        assertThat(repository.dailyRatingsOf("Alice_Test", UTC)).extracting(RatingPoint::timeClass)
                .containsExactly("blitz", "rapid");
    }

    @Test
    void findsTheBestRatingAndTheFirstDayItWasReached() {
        game("blitz", "2026-11-10T10:00:00Z", 1480);
        game("blitz", "2026-11-12T10:00:00Z", 1530);  // best, first reached here
        game("blitz", "2026-11-13T10:00:00Z", 1500);
        game("blitz", "2026-11-14T10:00:00Z", 1530);  // equalled later: not the date shown

        assertThat(repository.bestRatingsOf("Alice_Test", UTC)).containsExactly(
                new BestRating("blitz", 1530, LocalDate.parse("2026-11-12")));
    }

    @Test
    void readsOnlyTheImportedPlayersRatings() {
        game("blitz", "2026-11-14T10:00:00Z", 1500);  // Alice is White at 1500, Bob Black at 1480

        assertThat(repository.dailyRatingsOf("Alice_Test", UTC)).extracting(RatingPoint::rating)
                .containsExactly(1500);
        assertThat(repository.dailyRatingsOf("bob_test", UTC)).isEmpty();
    }

    // --- filters (#27) ---

    @Test
    void keepsOnlyTheChosenTimeControlAndDays() {
        game("blitz", "2026-10-31T12:00:00Z", 1490);
        game("blitz", "2026-11-14T12:00:00Z", 1500);
        game("rapid", "2026-11-14T12:00:00Z", 1600);
        game("blitz", "2026-12-01T12:00:00Z", 1510);

        Filters novemberBlitz = new Filters("blitz", null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(repository.dailyRatingsOf("Alice_Test", UTC, novemberBlitz)).containsExactly(
                new RatingPoint("blitz", LocalDate.parse("2026-11-14"), 1500));
        assertThat(repository.bestRatingsOf("Alice_Test", UTC, novemberBlitz)).containsExactly(
                new BestRating("blitz", 1500, LocalDate.parse("2026-11-14")));
    }

    /** A game Alice plays as White, ending at the given moment with the given rating afterwards. */
    private void game(String timeClass, String endedAt, int aliceRating) {
        Map<String, Object> game = TestData.aGame(alice, bob);
        game.put("time_class", timeClass);
        game.put("ended_at", OffsetDateTime.parse(endedAt));
        game.put("white_rating", aliceRating);
        data.insertGame(game);
    }
}
