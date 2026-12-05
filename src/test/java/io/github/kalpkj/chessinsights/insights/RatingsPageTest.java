package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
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

/** The rating page, with stubs behind it. No database. */
@WebMvcTest(RatingsController.class)
@Import(RatingsPageTest.Stubs.class)
class RatingsPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubRatingsRepository ratings;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 3, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        ratings.willReturn(
                List.of(new RatingPoint("blitz", LocalDate.parse("2026-11-12"), 1523),
                        new RatingPoint("blitz", LocalDate.parse("2026-11-14"), 1490),
                        new RatingPoint("rapid", LocalDate.parse("2026-11-14"), 1610)),
                List.of(new BestRating("blitz", 1523, LocalDate.parse("2026-11-12")),
                        new BestRating("rapid", 1610, LocalDate.parse("2026-11-14"))));
    }

    @Test
    void drawsOneChartPerTimeControlWithItsBestRating() throws Exception {
        mvc.perform(get("/players/Alice_Test/ratings"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Blitz")))
                .andExpect(content().string(containsString("Rapid")))
                .andExpect(content().string(containsString("Best 1,523, after a game on 12 November 2026")))
                .andExpect(content().string(containsString("<svg")));
    }

    @Test
    void namesEachDaysRatingForTooltipsAndScreenReaders() throws Exception {
        mvc.perform(get("/players/Alice_Test/ratings"))
                .andExpect(content().string(containsString("<title>14 November 2026: 1,490</title>")));
    }

    @Test
    void offersTheSameNumbersAsATable() throws Exception {
        mvc.perform(get("/players/Alice_Test/ratings"))
                .andExpect(content().string(containsString("<table")))
                .andExpect(content().string(containsString("12 November 2026")));
    }

    @Test
    void saysTheRatingIsTheOneAfterTheDaysLastGame() throws Exception {
        mvc.perform(get("/players/Alice_Test/ratings"))
                .andExpect(content().string(containsString("after your last game of the day")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/ratings"))
                .andExpect(status().isNotFound());
    }

    @Test
    void saysSoWhenThereAreNoGames() throws Exception {
        ratings.willReturn(List.of(), List.of());

        mvc.perform(get("/players/Alice_Test/ratings"))
                .andExpect(content().string(containsString("No games yet")));
    }

    // --- filters (#27) ---

    @Test
    void passesTheTimeControlAndDaysButNotTheColour() throws Exception {
        mvc.perform(get("/players/Alice_Test/ratings")
                .param("time", "blitz").param("color", "white").param("from", "2026-11-01"))
                .andExpect(content().string(containsString("name=\"time\"")))
                // A rating is the player's, whichever colour they had: no colour filter here.
                .andExpect(content().string(not(containsString("name=\"color\""))));

        assertThat(ratings.askedFilters).isEqualTo(new Filters("blitz", null, LocalDate.of(2026, 11, 1), null));
    }

    /** Hands Spring the stubs, in place of the real repositories. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubRatingsRepository ratingsRepository() {
            return new StubRatingsRepository();
        }
    }
}
