package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/** The results query against the real test database, rolled back after each test. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcResultsRepositoryTest {

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private ResultsRepository repository;
    private long alice;
    private long bob;
    private long carol;

    @BeforeEach
    void aliceIsImported() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcResultsRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        carol = data.insertPlayer("carol_test");
        jdbc.update("INSERT INTO imported_players VALUES (?, now(), now())", alice);
    }

    @Test
    void countsWinsDrawsAndLossesForEachColourAndTimeControl() {
        game(alice, bob, "1-0", "blitz");      // Alice White, wins
        game(alice, bob, "1/2-1/2", "blitz");  // Alice White, draws
        game(bob, alice, "1-0", "blitz");      // Alice Black, loses
        game(alice, carol, "1-0", "rapid");    // Alice White, wins

        assertThat(repository.resultsOf("Alice_Test")).containsExactly(
                new ResultRow("white", "blitz", 2, 1, 1, 0),
                new ResultRow("black", "blitz", 1, 0, 0, 1),
                new ResultRow("white", "rapid", 1, 1, 0, 0));
    }

    @Test
    void ordersTimeControlsFromFastestToSlowest() {
        game(alice, bob, "1-0", "daily");
        game(alice, bob, "1-0", "rapid");
        game(alice, bob, "1-0", "blitz");
        game(alice, bob, "1-0", "bullet");

        assertThat(repository.resultsOf("Alice_Test")).extracting(ResultRow::timeClass)
                .containsExactly("bullet", "blitz", "rapid", "daily");
    }

    @Test
    void countsOnlyTheImportedPlayersGames() {
        game(alice, bob, "1-0", "blitz");
        game(bob, carol, "1-0", "blitz");  // not Alice's game

        assertThat(repository.resultsOf("Alice_Test")).containsExactly(
                new ResultRow("white", "blitz", 1, 1, 0, 0));
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheirName() {
        game(alice, bob, "1-0", "blitz");

        assertThat(repository.resultsOf("alice_test")).hasSize(1);
    }

    @Test
    void hasNoResultsForSomeoneNeverImported() {
        game(alice, bob, "1-0", "blitz");  // Bob played, but was never imported

        assertThat(repository.resultsOf("bob_test")).isEmpty();
    }

    // --- filters (#27) ---

    @Test
    void keepsOnlyTheChosenTimeControlAndColour() {
        game(alice, bob, "1-0", "blitz");    // White, blitz
        game(alice, bob, "1-0", "rapid");    // White, rapid
        game(bob, alice, "1-0", "blitz");    // Black, blitz

        assertThat(repository.resultsOf("Alice_Test", new Filters("blitz", "white", null, null))).containsExactly(
                new ResultRow("white", "blitz", 1, 1, 0, 0));
    }

    @Test
    void keepsOnlyGamesBetweenTheDatesBothDaysIncluded() {
        gameOn("2026-09-30T12:00:00Z");
        gameOn("2026-10-01T12:00:00Z");
        gameOn("2026-10-31T12:00:00Z");
        gameOn("2026-11-01T12:00:00Z");

        Filters october = new Filters(null, null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        assertThat(repository.resultsOf("Alice_Test", october)).extracting(ResultRow::games).containsExactly(2);
    }

    private void gameOn(String endedAt) {
        Map<String, Object> game = TestData.aGame(alice, bob);
        game.put("ended_at", java.time.OffsetDateTime.parse(endedAt));
        data.insertGame(game);
    }

    private void game(long white, long black, String result, String timeClass) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("result", result);
        game.put("ended_by", switch (result) {
            case "1/2-1/2" -> "agreement";
            default -> "resignation";
        });
        game.put("time_class", timeClass);
        data.insertGame(game);
    }
}
