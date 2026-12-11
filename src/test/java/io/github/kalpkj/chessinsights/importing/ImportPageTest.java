package io.github.kalpkj.chessinsights.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesRegex;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException;
import io.github.kalpkj.chessinsights.chesscom.ChessComUnavailableException;
import io.github.kalpkj.chessinsights.importing.ImportSummary.FailedGame;

/**
 * A slice test of the import page: the controller and its template, with a
 * stub import behind them. No Chess.com, no database.
 */
@WebMvcTest(ImportController.class)
@Import(ImportPageTest.Stubs.class)
class ImportPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubGameImporter importer;

    @Autowired
    private HoldingExecutor background;

    @BeforeEach
    void startClean() {
        // Spring keeps one of each for all the tests in this class. Finish any
        // import a test left waiting, so no player is still "running", then
        // empty the stub.
        background.runAll();
        importer.reset();
    }

    // --- the form ---

    @Test
    void showsAFormThatPostsAUsername() throws Exception {
        mvc.perform(get("/import"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("method=\"post\"")))
                .andExpect(content().string(containsString("action=\"/import\"")))
                .andExpect(content().string(containsString("name=\"username\"")));
    }

    // --- importing ---

    @Test
    void startsTheImportThenGoesToItsProgress() throws Exception {
        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/import?username=alice_test"));

        assertThat(importer.usernames()).containsExactly("alice_test");
    }

    @Test
    void answersAtOnceAndImportsInTheBackground() throws Exception {
        background.hold();

        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"))
                .andExpect(redirectedUrl("/import?username=alice_test"));
        assertThat(importer.usernames()).as("nothing imported yet").isEmpty();

        background.runAll();
        assertThat(importer.usernames()).containsExactly("alice_test");
    }

    @Test
    void showsTheMonthAndTheGamesWhileTheImportRuns() throws Exception {
        String[] page = new String[1];
        importer.whileRunning(() -> page[0] = pageAt("/import?username=alice_test"));

        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"));

        assertThat(page[0])
                .contains("October 2026")
                .contains("month 3 of 4")
                .contains("2 new games")
                .contains("1 already stored")
                // HTMX asks for the progress again every 2 seconds, by itself.
                .contains("hx-get=\"/import/progress?username=alice_test\"")
                .contains("hx-trigger=\"every 2s\"");
    }

    @Test
    void sendsJustTheProgressToHtmx() throws Exception {
        String[] fragment = new String[1];
        importer.whileRunning(() -> fragment[0] = pageAt("/import/progress?username=alice_test"));

        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"));

        assertThat(fragment[0]).contains("month 3 of 4").doesNotContain("<form").doesNotContain("<html");
    }

    @Test
    void stopsAskingForProgressOnceTheImportIsDone() throws Exception {
        importer.willReturn(new ImportSummary(583, 0, 4, List.of()));
        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"));

        mvc.perform(get("/import/progress").param("username", "alice_test"))
                .andExpect(content().string(containsString("583 new games")))
                .andExpect(content().string(not(containsString("hx-trigger"))));
    }

    @Test
    void loadsHtmxFromTheAppItself() throws Exception {
        mvc.perform(get("/import"))
                .andExpect(content().string(matchesRegex("(?s).*<script src=\"/js/htmx.min-[0-9a-f]{32}\\.js\".*")));
    }

    @Test
    void startsNothingNewWhileAnImportForThePlayerRuns() throws Exception {
        background.hold();
        mvc.perform(post("/import").with(csrf()).param("username", "alice_test"));

        MvcResult again = mvc.perform(post("/import").with(csrf()).param("username", "Alice_Test"))
                .andExpect(redirectedUrl("/import?username=Alice_Test"))
                .andReturn();

        mvc.perform(get("/import").param("username", "Alice_Test").flashAttrs(again.getFlashMap()))
                .andExpect(content().string(containsString("already running")));
        assertThat(background.waiting()).isEqualTo(1);
    }

    @Test
    void saysSoWhenThereIsNoImportToShow() throws Exception {
        // As after the app restarts: whatever was running is gone.
        mvc.perform(get("/import").param("username", "bob_test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No import is running for bob_test")));
    }

    @Test
    void showsHowManyGamesWereAdded() throws Exception {
        importer.willReturn(new ImportSummary(583, 0, 4, List.of()));

        submitAndFollow("alice_test")
                .andExpect(content().string(containsString("583 new games")));
    }

    @Test
    void showsWhatHappenedToEveryGame() throws Exception {
        importer.willReturn(new ImportSummary(12, 3130, 4, List.of()));

        submitAndFollow("alice_test")
                .andExpect(content().string(containsString("Already stored")))
                .andExpect(content().string(containsString("3,130")))
                .andExpect(content().string(containsString("Skipped")))
                .andExpect(content().string(containsString("aborted games and chess variants")))
                .andExpect(content().string(containsString("Failed")))
                .andExpect(content().string(not(containsString("couldn’t be imported"))));
    }

    @Test
    void listsEachGameThatFailedWithALinkAndTheReason() throws Exception {
        importer.willReturn(new ImportSummary(1, 0, 0, List.of(
                new FailedGame("https://www.chess.com/game/live/2", "Illegal move Ke3 at ply 3"),
                new FailedGame("https://www.chess.com/game/live/7", "Unknown result: White win, Black something-new"))));

        submitAndFollow("alice_test")
                .andExpect(content().string(containsString("2 games couldn’t be imported")))
                .andExpect(content().string(containsString("href=\"https://www.chess.com/game/live/2\"")))
                .andExpect(content().string(containsString("Illegal move Ke3 at ply 3")))
                .andExpect(content().string(containsString("href=\"https://www.chess.com/game/live/7\"")))
                .andExpect(content().string(containsString("something-new")));
    }

    @Test
    void linksOnlyToChessComAddresses() throws Exception {
        // The address comes from Chess.com's data. If it were ever something
        // else, a link could run script when clicked, so it's shown as text.
        importer.willReturn(new ImportSummary(0, 0, 0, List.of(
                new FailedGame("javascript:alert(1)", "Unknown result"))));

        submitAndFollow("alice_test")
                .andExpect(content().string(containsString("javascript:alert(1)")))
                .andExpect(content().string(not(containsString("href=\"javascript"))));
    }

    @Test
    void ignoresSpacesAroundTheUsername() throws Exception {
        mvc.perform(post("/import").with(csrf()).param("username", "  alice_test  "));

        assertThat(importer.usernames()).containsExactly("alice_test");
    }

    // --- what goes wrong ---

    @Test
    void explainsAUsernameChessComDoesNotKnow() throws Exception {
        importer.willThrow(new ChessComPlayerNotFoundException("nobody_test"));

        submitAndFollow("nobody_test")
                .andExpect(content().string(containsString("Chess.com has no player called")))
                .andExpect(content().string(containsString("nobody_test")))
                .andExpect(content().string(not(containsString("new games"))));
    }

    @Test
    void explainsThatChessComCannotBeReached() throws Exception {
        importer.willThrow(new ChessComUnavailableException("503", null));

        submitAndFollow("alice_test")
                .andExpect(content().string(containsString("Chess.com can’t be reached")));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", "   ", "ab", "has space", "../admin", "a_name_far_too_long_for_chess_com"})
    void refusesSomethingThatCannotBeAUsername(String username) throws Exception {
        submitAndFollow(username)
                .andExpect(content().string(containsString("isn’t a Chess.com username")));

        assertThat(importer.usernames()).isEmpty();
    }

    @Test
    void keepsWhatWasTypedAfterAMistake() throws Exception {
        importer.willThrow(new ChessComPlayerNotFoundException("nobody_test"));

        submitAndFollow("nobody_test")
                .andExpect(content().string(containsString("value=\"nobody_test\"")));
    }

    // --- helpers ---

    /**
     * Submits the form, then does what a browser does with the redirect: asks
     * for the page again, carrying the "flash" values the POST left for it.
     */
    private ResultActions submitAndFollow(String username) throws Exception {
        MvcResult posted = mvc.perform(post("/import").with(csrf()).param("username", username))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return mvc.perform(get(posted.getResponse().getRedirectedUrl()).flashAttrs(posted.getFlashMap()))
                .andExpect(status().isOk());
    }

    /** The page's HTML, for a test to look at while an import is still running. */
    private String pageAt(String address) {
        try {
            return mvc.perform(get(address)).andReturn().getResponse().getContentAsString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Hands Spring the stub and a background runner the test controls, in place of the real ones. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubGameImporter gameImporter() {
            return new StubGameImporter();
        }

        @Bean
        HoldingExecutor background() {
            return new HoldingExecutor();
        }

        @Bean
        ImportJobs importJobs(StubGameImporter importer, HoldingExecutor background) {
            return new ImportJobs(importer, background);
        }
    }
}
