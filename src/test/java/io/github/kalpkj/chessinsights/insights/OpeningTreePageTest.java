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
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;

/** The opening tree page, with stubs behind it. No database. */
@WebMvcTest(OpeningTreeController.class)
@Import(OpeningTreePageTest.Stubs.class)
class OpeningTreePageTest {

    private static final Line START = new Line(1, Line.START, null, List.of());
    private static final Line AFTER_E4_E5 = new Line(3, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -",
            "King's Pawn Game", List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5")));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubOpeningTreeRepository tree;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        tree.willReturn(Optional.of(START), List.of(
                new TreeMove("e4", "e2e4", 10, 5, 2, 3),
                new TreeMove("d4", "d2d4", 4, 3, 0, 1)));
    }

    @Test
    void startsFromTheStartingPositionAsWhite() throws Exception {
        mvc.perform(get("/players/Alice_Test/tree"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your moves")))
                .andExpect(content().string(stringContainsInOrder("e4", "10", "50%", "60.0%", "d4", "75.0%")));

        assertThat(tree.askedForLine).isEmpty();
        assertThat(tree.askedForColor).isEqualTo("white");
    }

    @Test
    void linksEachMoveToThePositionAfterIt() throws Exception {
        mvc.perform(get("/players/Alice_Test/tree"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4\"")));
    }

    @Test
    void readsTheColourAndTheMovesFromTheAddress() throws Exception {
        tree.willReturn(Optional.of(AFTER_E4_E5), List.of(new TreeMove("Nf3", "g1f3", 5, 1, 0, 4)));

        mvc.perform(get("/players/Alice_Test/tree").param("color", "black").param("moves", "e2e4,e7e5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Their replies")))
                .andExpect(content().string(containsString("King&#39;s Pawn Game")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=black&amp;moves=e2e4,e7e5,g1f3\"")));

        assertThat(tree.askedForLine).containsExactly("e2e4", "e7e5");
        assertThat(tree.askedForColor).isEqualTo("black");
    }

    @Test
    void showsThePathWithALinkBackToEachStep() throws Exception {
        tree.willReturn(Optional.of(AFTER_E4_E5), List.of());

        mvc.perform(get("/players/Alice_Test/tree").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4\">1. e4</a>")))
                .andExpect(content().string(containsString("e5")));
    }

    @Test
    void linksToTheGamesThatReachedThePosition() throws Exception {
        tree.willReturn(Optional.of(AFTER_E4_E5), List.of());

        mvc.perform(get("/players/Alice_Test/tree").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games?color=white&amp;moves=e2e4,e7e5\"")));
    }

    @Test
    void offersTheOtherColourForTheSamePosition() throws Exception {
        mvc.perform(get("/players/Alice_Test/tree"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=black&amp;moves=\"")));
    }

    @Test
    void saysSoWhenNoGameContinuedFromThePosition() throws Exception {
        tree.willReturn(Optional.of(AFTER_E4_E5), List.of());

        mvc.perform(get("/players/Alice_Test/tree").param("moves", "e2e4,e7e5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("None of your games as White played on from here")));
    }

    @Test
    void answersNotFoundForALineNeverPlayed() throws Exception {
        tree.willReturn(Optional.empty(), List.of());

        mvc.perform(get("/players/Alice_Test/tree").param("moves", "e2e4,d7d5"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("No game reached this position")));
    }

    // --- filters (#27) ---

    @Test
    void passesTheFiltersButTakesTheColourFromThePage() throws Exception {
        mvc.perform(get("/players/Alice_Test/tree").param("color", "black").param("time", "blitz"));

        assertThat(tree.askedForColor).isEqualTo("black");
        assertThat(tree.askedFilters).isEqualTo(new Filters("blitz", null, null, null));
    }

    @Test
    void keepsTheFiltersAsItMovesThroughTheTree() throws Exception {
        mvc.perform(get("/players/Alice_Test/tree").param("time", "blitz"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4&amp;time=blitz\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=black&amp;moves=&amp;time=blitz\"")))
                // The filter bar sends the colour and the position along, and offers no colour of its own.
                .andExpect(content().string(containsString("<input type=\"hidden\" name=\"color\" value=\"white\">")))
                .andExpect(content().string(containsString("<input type=\"hidden\" name=\"moves\" value=\"\">")))
                .andExpect(content().string(not(containsString("<select name=\"color\">"))));
    }

    @ParameterizedTest(name = "moves={0}")
    @ValueSource(strings = {"e4", "e2e4,,e7e5", "e2e4;DROP", "e2e9"})
    void answersNotFoundForMovesThatArentUci(String moves) throws Exception {
        mvc.perform(get("/players/Alice_Test/tree").param("moves", moves))
                .andExpect(status().isNotFound());

        assertThat(tree.askedForLine).isNull();  // never reached the database
    }

    @Test
    void marksMovesPlayedInFewerThanTwentyGames() throws Exception {
        tree.willReturn(Optional.of(START), List.of(
                new TreeMove("e4", "e2e4", 40, 20, 0, 20),
                new TreeMove("d4", "d2d4", 4, 3, 0, 1)));

        mvc.perform(get("/players/Alice_Test/tree"))
                .andExpect(content().string(stringContainsInOrder("d4", "few-label\">few games</span>")))
                .andExpect(content().string(not(stringContainsInOrder("e4", "few-label\">few games</span>", "d4"))));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/tree"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("bob_test hasn’t been imported")));
    }

    /** Hands Spring the stubs, in place of the real repositories. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubOpeningTreeRepository openingTreeRepository() {
            return new StubOpeningTreeRepository();
        }
    }
}
