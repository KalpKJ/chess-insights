package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;

/** The player page, with a stub behind it. No database. */
@WebMvcTest(DashboardController.class)
@Import(DashboardPageTest.Stubs.class)
class DashboardPageTest {

    // Noon UTC: the same date in every time zone from -11 to +11.
    private static final ImportedPlayer ALICE = new ImportedPlayer("Alice_Test", 3130,
            Instant.parse("2026-11-15T12:00:00Z"), Instant.parse("2026-11-30T12:00:00Z"),
            Instant.parse("2026-12-02T12:00:00Z"));

    @Autowired
    private MockMvc mvc;

    private static final Line AFTER_E4_E5 = new Line(3, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -",
            "King's Pawn Game", List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5")));

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubResultsRepository results;

    @Autowired
    private StubRatingsRepository ratings;

    @Autowired
    private StubLeaksRepository leaks;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(ALICE);
        results.willReturn(List.of(
                new ResultRow("white", "blitz", 10, 5, 0, 5),
                new ResultRow("white", "rapid", 10, 6, 2, 2),
                new ResultRow("black", "blitz", 5, 1, 0, 4)));
        ratings.willReturn(
                List.of(new RatingPoint("blitz", LocalDate.parse("2026-11-12"), 1523),
                        new RatingPoint("blitz", LocalDate.parse("2026-11-14"), 1490)),
                List.of());
        leaks.willReturn(new Leaks(7, List.of(
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, new UsualMove("Nf3", "g1f3", 12), 42))));
    }

    // --- the dashboard (#25) ---

    @Test
    void spellsOutWinsDrawsAndLossesBesideTheBar() throws Exception {
        // The bar is drawn for the eye; the words carry the numbers (#84).
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("11 won, 2 drawn, 7 lost")))
                .andExpect(content().string(containsString("class=\"wdl\" aria-hidden=\"true\"")));
    }

    @Test
    void navigatesBetweenThePlayersPagesMarkingThisOne() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("<nav class=\"player-nav\" aria-label=\"Alice_Test’s pages\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test\" aria-current=\"page\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games\"")));
    }

    @Test
    void showsTheScoreAsWhiteAndAsBlack() throws Exception {
        // White: 20 games, 11 won, 2 drawn: 60.0%. Black: 5 games, 1 won: 20.0%, few games.
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(stringContainsInOrder("As White", "20", "60.0%", "As Black", "5", "20.0%", "few games")));
    }

    @Test
    void drawsARatingTrendForEachTimeControlOverTheLast90Days() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("<polyline")))
                .andExpect(content().string(containsString("Blitz: from 1,523 to 1,490, down 33")))
                .andExpect(content().string(containsString("last 90 days")));

        // 2 December and the 89 days before it.
        assertThat(ratings.askedFilters).isEqualTo(new Filters(null, null, LocalDate.of(2026, 9, 4), null));
    }

    @Test
    void drawsTheTrendOverTheChosenDaysInstead() throws Exception {
        mvc.perform(get("/players/Alice_Test").param("from", "2026-01-01").param("to", "2026-06-30"));

        assertThat(ratings.askedFilters)
                .isEqualTo(new Filters(null, null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)));
    }

    @Test
    void showsTheThreeMostCostlyLeaks() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("1. e4 e5")))
                .andExpect(content().string(containsString("4.0")))
                .andExpect(content().string(containsString("All 7 leaks")));

        assertThat(leaks.askedLimit).isEqualTo(3);
    }

    @Test
    void opensAGameAtEachTopLeaksPosition() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/42?ply=2\"")));
    }

    @Test
    void passesEachPartTheFiltersItCanUse() throws Exception {
        mvc.perform(get("/players/Alice_Test")
                .param("time", "blitz").param("color", "white").param("from", "2026-10-01"));

        assertThat(results.askedFilters).isEqualTo(new Filters("blitz", "white", LocalDate.of(2026, 10, 1), null));
        assertThat(ratings.askedFilters).isEqualTo(new Filters("blitz", null, LocalDate.of(2026, 10, 1), null));
        assertThat(leaks.askedFilters).isEqualTo(new Filters("blitz", "white", null, null));
    }

    @Test
    void keepsTheFiltersInItsLinks() throws Exception {
        mvc.perform(get("/players/Alice_Test").param("time", "blitz"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/results?time=blitz\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/leaks?time=blitz\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4,e7e5&amp;time=blitz\"")));
    }

    @Test
    void saysSoWhenNoGameMatches() throws Exception {
        results.willReturn(List.of());

        mvc.perform(get("/players/Alice_Test").param("time", "daily"))
                .andExpect(content().string(containsString("No games match these filters")));
    }

    @Test
    void showsAnImportedPlayersGames() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice_Test")))
                .andExpect(content().string(containsString("3,130 games")))
                .andExpect(content().string(containsString("15 November 2026")))
                .andExpect(content().string(containsString("2 December 2026")));
    }

    @Test
    void linksToThePlayersResults() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/results\"")));
    }

    @Test
    void linksToThePlayersResultsByOpening() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/openings\"")));
    }

    @Test
    void linksToThePlayersOpeningTree() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree\"")));
    }

    @Test
    void linksToThePlayersLeaks() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/leaks\"")));
    }

    @Test
    void linksToThePlayersRatings() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/ratings\"")));
    }

    @Test
    void findsThePlayerWhateverTheCaseOfTheAddress() throws Exception {
        mvc.perform(get("/players/alice_test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice_Test")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("bob_test hasn’t been imported")))
                .andExpect(content().string(containsString("href=\"/import\"")));
    }

    /** Hands Spring the stubs and a stopped clock, in place of the real repository. */
    @Test
    void saysHowManyDrillCardsAreDueToday() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("3 cards due today")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/drills/due\"")));
    }

    @Test
    void showsThePracticeStreak() throws Exception {
        mvc.perform(get("/players/Alice_Test"))
                .andExpect(content().string(containsString("4-day practice streak")))
                .andExpect(content().string(containsString("longest 9 days")));
    }

    @TestConfiguration
    static class Stubs {

        @Bean
        Practice practice() {
            return new Practice() {
                @Override
                public int countDueToday(String username) {
                    return 3;
                }

                @Override
                public Streak streak(String username) {
                    return new Streak(4, 9);
                }
            };
        }

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubResultsRepository resultsRepository() {
            return new StubResultsRepository();
        }

        @Bean
        StubRatingsRepository ratingsRepository() {
            return new StubRatingsRepository();
        }

        @Bean
        StubLeaksRepository leaksRepository() {
            return new StubLeaksRepository();
        }

        /** Today is 2 December 2026, noon in Winnipeg, whatever the real date. */
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-02T18:00:00Z"), ZoneId.of("America/Winnipeg"));
        }
    }
}
