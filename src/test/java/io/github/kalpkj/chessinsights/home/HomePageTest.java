package io.github.kalpkj.chessinsights.home;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesRegex;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.games.GameTotals;
import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;

/**
 * A slice test: starts only the web part of the app (this controller, the
 * templates, MockMvc), sends a pretend browser request to "/", and checks
 * the HTML that comes back. The repositories are stubs, so no database
 * is needed.
 */
@WebMvcTest(HomeController.class)
@Import(HomePageTest.Stubs.class)
class HomePageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubGameTotalsRepository totals;

    @Autowired
    private StubImportedPlayerRepository players;

    @BeforeEach
    void someGames() {
        players.willReturn();
        // Noon UTC is the same date in every time zone from -11 to +11, so this
        // test passes wherever it runs.
        totals.willReturn(new GameTotals(583, Instant.parse("2026-11-15T12:00:00Z")));
    }

    @Test
    void showsTheDatabaseFactsOnThePage() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("test_db")))
                .andExpect(content().string(containsString("PostgreSQL 17.0")))
                .andExpect(content().string(containsString("2026-11-27 09:30:00")));
    }

    @Test
    void sharesTheSiteHeaderWithoutAPlayersNavigation() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("<header class=\"site-header\">")))
                .andExpect(content().string(containsString("class=\"brand\" href=\"/\"")))
                .andExpect(content().string(not(containsString("player-nav"))));
    }

    @Test
    void linksToTheImportPage() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/import\"")));
    }

    @Test
    void showsHowManyGamesThereAreAndWhenTheLatestEnded() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("583 games")))
                .andExpect(content().string(containsString("15 November 2026")));
    }

    @Test
    void sendsSomeoneWithNoGamesToTheImportPage() throws Exception {
        totals.willReturn(new GameTotals(0, null));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No games yet")))
                .andExpect(content().string(not(containsString("Latest game"))));
    }

    @Test
    void listsEachImportedPlayerWithALinkToTheirPage() throws Exception {
        players.willReturn(new ImportedPlayer("Alice_Test", 583, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test\"")))
                .andExpect(content().string(containsString("583 games")));
    }

    @Test
    void groupsTheThousandsInALargeCount() throws Exception {
        totals.willReturn(new GameTotals(3130, Instant.parse("2026-11-15T12:00:00Z")));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("3,130 games")));
    }

    @Test
    void saysOneGameNotOneGames() throws Exception {
        totals.willReturn(new GameTotals(1, Instant.parse("2026-11-15T12:00:00Z")));

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("1 game")))
                .andExpect(content().string(not(containsString("1 games"))));
    }

    /** Hands Spring the stubs, in place of the real repositories. */
    @TestConfiguration
    static class Stubs {

        @Bean
        DatabaseInfoRepository databaseInfoRepository() {
            return new StubDatabaseInfoRepository(
                    new DatabaseInfo("test_db", "PostgreSQL 17.0", LocalDateTime.of(2026, 11, 27, 9, 30)));
        }

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubGameTotalsRepository gameTotalsRepository() {
            return new StubGameTotalsRepository(new GameTotals(0, null));
        }
    }

    // #28: a stylesheet's address carries a hash of what is in it, so a changed
    // file gets a new address and no browser keeps showing its old copy.
    private static final Pattern VERSIONED_CSS = Pattern.compile("href=\"(/css/app-[0-9a-f]{32}\\.css)\"");

    @Test
    void linksTheStylesheetByAHashOfWhatIsInIt() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(matchesRegex("(?s).*" + VERSIONED_CSS.pattern() + ".*")));
    }

    @Test
    void letsBrowsersKeepAVersionedFileForAYear() throws Exception {
        String page = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();
        Matcher css = VERSIONED_CSS.matcher(page);
        org.assertj.core.api.Assertions.assertThat(css.find()).as("a versioned stylesheet link").isTrue();

        mvc.perform(get(css.group(1)))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=31536000")));
    }
}
