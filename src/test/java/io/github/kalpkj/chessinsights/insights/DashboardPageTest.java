package io.github.kalpkj.chessinsights.insights;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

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

    @Autowired
    private StubImportedPlayerRepository players;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(ALICE);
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

    /** Hands Spring the stub, in place of the real repository. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }
    }
}
