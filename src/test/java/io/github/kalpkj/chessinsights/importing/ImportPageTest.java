package io.github.kalpkj.chessinsights.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @BeforeEach
    void startClean() {
        // Spring keeps one stub for all the tests in this class, so empty it first.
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
    void importsThePlayersGamesThenGoesBackToThePage() throws Exception {
        mvc.perform(post("/import").param("username", "alice_test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/import"));

        assertThat(importer.usernames()).containsExactly("alice_test");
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
        mvc.perform(post("/import").param("username", "  alice_test  "));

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
        MvcResult posted = mvc.perform(post("/import").param("username", username))
                .andExpect(redirectedUrl("/import"))
                .andReturn();
        return mvc.perform(get("/import").flashAttrs(posted.getFlashMap()))
                .andExpect(status().isOk());
    }

    /** Hands Spring the stub, in place of the real import service. */
    @TestConfiguration
    static class Stubs {

        @Bean
        StubGameImporter gameImporter() {
            return new StubGameImporter();
        }
    }
}
