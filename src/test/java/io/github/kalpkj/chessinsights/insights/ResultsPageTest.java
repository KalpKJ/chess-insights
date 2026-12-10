package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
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

/** The results page, with stubs behind it. No database. */
@WebMvcTest(ResultsController.class)
@Import(ResultsPageTest.Stubs.class)
class ResultsPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubResultsRepository results;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        results.willReturn(List.of(
                new ResultRow("white", "blitz", 10, 3, 2, 5),
                new ResultRow("black", "rapid", 3, 1, 1, 1)));
    }

    @Test
    void marksResultsAsTheCurrentPageInTheNavigation() throws Exception {
        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/results\" aria-current=\"page\"")))
                .andExpect(content().string(not(containsString("href=\"/players/Alice_Test\" aria-current"))));
    }

    @Test
    void showsEachColourAndTimeControlWithItsShareAndScore() throws Exception {
        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice_Test")))
                .andExpect(content().string(containsString("Blitz")))
                .andExpect(content().string(containsString("White")))
                .andExpect(content().string(containsString("30%")))   // 3 wins of 10
                .andExpect(content().string(containsString("40.0%"))) // score: (3 + 1) / 10
                .andExpect(content().string(containsString("34%")))   // a third, rounded to add up
                .andExpect(content().string(containsString("50.0%"))); // score: (1 + 0.5) / 3
    }

    @Test
    void marksAScoreFromFewerThanTwentyGames() throws Exception {
        results.willReturn(List.of(
                new ResultRow("white", "blitz", 25, 10, 5, 10),
                new ResultRow("black", "rapid", 3, 1, 1, 1)));

        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(content().string(stringContainsInOrder("Blitz", "50.0%</td>", "Rapid", "50.0%", "few-label\">few games</span>")))
                .andExpect(content().string(containsString("fewer than 20 games")));
    }

    @Test
    void doesNotMarkAScoreFromTwentyGamesOrMore() throws Exception {
        results.willReturn(List.of(new ResultRow("white", "blitz", 25, 10, 5, 10)));

        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(content().string(not(containsString("few-label\">few games</span>"))));
    }

    // --- filters (#27) ---

    @Test
    void passesTheFiltersInTheAddressToTheQuery() throws Exception {
        mvc.perform(get("/players/Alice_Test/results")
                .param("time", "blitz").param("color", "white").param("from", "2026-10-01").param("to", "2026-10-31"));

        assertThat(results.askedFilters).isEqualTo(
                new Filters("blitz", "white", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    void showsNoFiltersWhenTheAddressHasNone() throws Exception {
        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(content().string(not(containsString("Showing:"))));

        assertThat(results.askedFilters).isEqualTo(Filters.NONE);
    }

    @Test
    void showsTheFilterBarWithTheChosenValues() throws Exception {
        mvc.perform(get("/players/Alice_Test/results").param("time", "blitz").param("from", "2026-10-01"))
                .andExpect(content().string(containsString("<option value=\"blitz\" selected=\"selected\">")))
                .andExpect(content().string(containsString("name=\"from\" value=\"2026-10-01\"")))
                // htmx: on any change, fetch the page for the new filters, keep only
                // its #results part, and put the new address in the address bar.
                .andExpect(content().string(containsString("hx-trigger=\"change\"")))
                .andExpect(content().string(containsString("hx-select=\"#results\"")))
                .andExpect(content().string(containsString("hx-push-url=\"true\"")));
    }

    @Test
    void saysWhichFiltersAreOn() throws Exception {
        mvc.perform(get("/players/Alice_Test/results").param("time", "blitz").param("color", "white"))
                .andExpect(content().string(containsString("Showing: Blitz games as White")));
    }

    @Test
    void saysWhenNoGameMatchesTheFilters() throws Exception {
        results.willReturn(List.of());

        mvc.perform(get("/players/Alice_Test/results").param("time", "daily"))
                .andExpect(content().string(containsString("No games match these filters")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/results"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("bob_test hasn’t been imported")));
    }

    @Test
    void saysSoWhenThereAreNoGames() throws Exception {
        results.willReturn(List.of());

        mvc.perform(get("/players/Alice_Test/results"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No games yet")));
    }

    /** Hands Spring the stubs, in place of the real repositories. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubResultsRepository resultsRepository() {
            return new StubResultsRepository();
        }
    }
}
