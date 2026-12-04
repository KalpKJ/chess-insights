package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
@WebMvcTest(OpeningsController.class)
@Import(OpeningsPageTest.Stubs.class)
class OpeningsPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubOpeningResultsRepository openings;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        openings.willReturn(List.of(
                new OpeningRow("Pirc Defense", "black", 10, 5, 2, 3),
                new OpeningRow("Italian Game", "white", 8, 6, 0, 2),
                new OpeningRow("Grob Opening", "white", 1, 0, 0, 1),
                new OpeningRow("King's Gambit", "white", 2, 1, 0, 1)));
    }

    @Test
    void showsEachOpeningAndColourWithItsShareAndScore() throws Exception {
        mvc.perform(get("/players/Alice_Test/openings"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice_Test")))
                .andExpect(content().string(containsString("Pirc Defense")))
                .andExpect(content().string(containsString("Black")))
                .andExpect(content().string(containsString("50%")))     // 5 wins of 10
                .andExpect(content().string(containsString("60.0%")))   // score: (5 + 1) / 10
                .andExpect(content().string(containsString("75.0%")));  // score: 6 / 8
    }

    @Test
    void escapesOpeningNames() throws Exception {
        openings.willReturn(List.of(new OpeningRow("Bishop's Opening", "white", 5, 5, 0, 0)));

        mvc.perform(get("/players/Alice_Test/openings"))
                .andExpect(content().string(containsString("Bishop&#39;s Opening")));
    }

    @Test
    void saysHowManyOpeningsWereHidden() throws Exception {
        mvc.perform(get("/players/Alice_Test/openings"))
                .andExpect(content().string(containsString("2 openings with fewer than 5 games are hidden (3 games)")))
                .andExpect(content().string(not(containsString("Grob Opening"))));
    }

    @Test
    void sortsByGamesUnlessAskedForScore() throws Exception {
        mvc.perform(get("/players/Alice_Test/openings"))
                .andExpect(content().string(stringContainsInOrder("Pirc Defense", "Italian Game")))
                .andExpect(content().string(containsString("aria-sort=\"descending\">Games")));

        mvc.perform(get("/players/Alice_Test/openings").param("sort", "score"))
                .andExpect(content().string(stringContainsInOrder("Italian Game", "Pirc Defense")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/openings?sort=games\"")));
    }

    @Test
    void marksOpeningsWithFewerThanTwentyGamesButStillListsThem() throws Exception {
        // Pirc 10 games, Italian 8: both shown, both marked.
        mvc.perform(get("/players/Alice_Test/openings").param("sort", "score"))
                .andExpect(content().string(stringContainsInOrder(
                        "Italian Game", "few-label\">few games</span>", "Pirc Defense", "few-label\">few games</span>")));
    }

    // --- filters (#27) ---

    @Test
    void passesTheFiltersInTheAddressToTheQuery() throws Exception {
        mvc.perform(get("/players/Alice_Test/openings").param("time", "rapid").param("color", "black"));

        assertThat(openings.askedFilters).isEqualTo(new Filters("rapid", "black", null, null));
    }

    @Test
    void keepsTheFiltersWhenSortingAndTheSortWhenFiltering() throws Exception {
        mvc.perform(get("/players/Alice_Test/openings").param("time", "blitz"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/openings?sort=score&amp;time=blitz\"")));

        mvc.perform(get("/players/Alice_Test/openings").param("sort", "score"))
                .andExpect(content().string(containsString("<input type=\"hidden\" name=\"sort\" value=\"score\">")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/openings"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("bob_test hasn’t been imported")));
    }

    @Test
    void saysSoWhenThereAreNoGames() throws Exception {
        openings.willReturn(List.of());

        mvc.perform(get("/players/Alice_Test/openings"))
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
        StubOpeningResultsRepository openingResultsRepository() {
            return new StubOpeningResultsRepository();
        }
    }
}
