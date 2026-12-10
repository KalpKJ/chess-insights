package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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

/** The games-reaching-a-position page, with stubs behind it. No database. */
@WebMvcTest(GamesController.class)
@Import(GamesPageTest.Stubs.class)
class GamesPageTest {

    private static final Line AFTER_E4_E5 = new Line(3, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -",
            "King's Pawn Game", List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5")));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubOpeningTreeRepository tree;

    @Autowired
    private StubGamesRepository games;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        tree.willReturn(Optional.of(AFTER_E4_E5), List.of());
        games.willReturn(new GamesList(120, List.of(
                new GameSummary(2, 2, "https://www.chess.com/game/live/2", Instant.parse("2026-10-03T10:00:00Z"),
                        "blitz", "bob_test", 1480, "loss"))));
    }

    @Test
    void listsTheGamesThatReachedThePosition() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("color", "black").param("moves", "e2e4,e7e5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1. e4 e5")))
                .andExpect(content().string(containsString("3 October 2026")))
                .andExpect(content().string(containsString("bob_test")))
                .andExpect(content().string(containsString("1,480")))
                .andExpect(content().string(containsString("Loss")))
                .andExpect(content().string(containsString("href=\"https://www.chess.com/game/live/2\"")));

        assertThat(tree.askedForLine).containsExactly("e2e4", "e7e5");
        assertThat(games.askedForColor).isEqualTo("black");
    }

    @Test
    void linksEachGameToItsReplayAtThePosition() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/2?ply=2\"")));
    }

    @Test
    void saysHowManyGamesThereAreInAll() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(containsString("The 1 most recent of 120 games")));
    }

    @Test
    void linksBackToTheOpeningTree() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4,e7e5\"")));
    }

    @Test
    void linksOnlyToChessComGames() throws Exception {
        games.willReturn(new GamesList(1, List.of(
                new GameSummary(3, 2, "javascript:alert(1)", Instant.parse("2026-10-03T10:00:00Z"),
                        "blitz", "bob_test", 1480, "win"))));

        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,e7e5"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("javascript:"))));
    }

    // --- filters (#27) ---

    @Test
    void passesTheFiltersAndKeepsThemOnTheWayBackToTheTree() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,e7e5").param("from", "2026-10-01"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4,e7e5&amp;from=2026-10-01\"")));

        assertThat(games.askedFilters).isEqualTo(new Filters(null, null, LocalDate.of(2026, 10, 1), null));
    }

    @Test
    void answersNotFoundForALineNeverPlayed() throws Exception {
        tree.willReturn(Optional.empty(), List.of());

        mvc.perform(get("/players/Alice_Test/games").param("moves", "e2e4,d7d5"))
                .andExpect(status().isNotFound());
    }

    @Test
    void answersNotFoundForMovesThatArentUci() throws Exception {
        mvc.perform(get("/players/Alice_Test/games").param("moves", "e4"))
                .andExpect(status().isNotFound());
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/games"))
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

        @Bean
        StubGamesRepository gamesRepository() {
            return new StubGamesRepository();
        }
    }
}
