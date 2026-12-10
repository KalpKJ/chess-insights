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

/** The leaks page, with stubs behind it. No database. */
@WebMvcTest(LeaksController.class)
@Import(LeaksPageTest.Stubs.class)
class LeaksPageTest {

    private static final Line AFTER_E4_E5 = new Line(3, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -",
            "King's Pawn Game", List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5")));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubLeaksRepository leaks;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        // 20 games, 6 points, usually 50%: 30.0%, costing 4.0 points.
        leaks.willReturn(new Leaks(7, List.of(
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, new UsualMove("Nf3", "g1f3", 12), 42))));
    }

    @Test
    void showsEachLeakWithItsScoreAndCost() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1. e4 e5")))
                .andExpect(content().string(containsString("King&#39;s Pawn Game")))
                .andExpect(content().string(containsString("30.0%")))
                .andExpect(content().string(containsString("50.0%")))
                .andExpect(content().string(containsString("4.0")));
    }

    @Test
    void showsTheMoveUsuallyPlayedThere() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("Nf3")))
                .andExpect(content().string(containsString("12 of 20")));
    }

    @Test
    void saysWhenTheUsualMoveIsFineAndTheTroubleComesLater() throws Exception {
        leaks.willReturn(new Leaks(1, List.of(
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, new UsualMove("Nf3", "g1f3", 12, 0), 42))));

        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("Your move is fine here: the trouble comes later.")));
    }

    @Test
    void saysNothingOfTheKindWhenTheUsualMoveIsAMistakeOrNotYetJudged() throws Exception {
        leaks.willReturn(new Leaks(2, List.of(
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, new UsualMove("Qh5", "d1h5", 12, 65), 42),
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, new UsualMove("Nf3", "g1f3", 12), 42))));

        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(not(containsString("the trouble comes later"))));
    }

    @Test
    void explainsWhatALeakIsAndOffersButtonsToFollowOne() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("A leak is a position you reach often and score badly from")))
                .andExpect(content().string(containsString("<a class=\"button small\" href=\"/players/Alice_Test/games/42?ply=2\">Replay</a>")));
    }

    @Test
    void coloursAScoreWellBelowEven() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("class=\"num score-down\"")));
    }

    @Test
    void linksToTheOpeningTreeAndTheGames() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4,e7e5\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games?color=white&amp;moves=e2e4,e7e5\"")));
    }

    @Test
    void opensAGameAtTheLeaksPosition() throws Exception {
        // The leak's line is 1.e4 e5, from game 42: its replay opens at ply 2.
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/42?ply=2\"")));
    }

    @Test
    void saysHowManyLeaksThereAreInAll() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("The 1 most costly of 7 leaks")));
    }

    @Test
    void saysWhenEveryGameEndedThere() throws Exception {
        leaks.willReturn(new Leaks(1, List.of(new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, null, 42))));

        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(containsString("Every game ended here")));
    }

    @Test
    void saysSoWhenThereAreNoLeaks() throws Exception {
        leaks.willReturn(new Leaks(0, List.of()));

        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No leaks")));
    }

    @Test
    void marksALeakFromFewerThanTwentyGames() throws Exception {
        leaks.willReturn(new Leaks(2, List.of(
                new Leak("white", AFTER_E4_E5, 20, 6.0, 0.5, null, 42),
                new Leak("black", AFTER_E4_E5, 8, 2.0, 0.5, null, 42))));

        mvc.perform(get("/players/Alice_Test/leaks"))
                .andExpect(content().string(stringContainsInOrder("White", "30.0%</td>", "Black", "25.0%", "few-label\">few games</span>")));
    }

    // --- filters (#27) ---

    @Test
    void filtersByTimeControlAndColourButNotByDate() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks")
                .param("time", "blitz").param("color", "white").param("from", "2026-10-01"))
                .andExpect(content().string(containsString("name=\"time\"")))
                .andExpect(content().string(containsString("name=\"color\"")))
                .andExpect(content().string(not(containsString("name=\"from\""))))
                .andExpect(content().string(containsString("Leaks can’t be filtered by date")));

        assertThat(leaks.askedFilters).isEqualTo(new Filters("blitz", "white", null, null));
    }

    @Test
    void keepsTheTimeControlOnTheWayToTheTreeAndTheGames() throws Exception {
        mvc.perform(get("/players/Alice_Test/leaks").param("time", "blitz"))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/tree?color=white&amp;moves=e2e4,e7e5&amp;time=blitz\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games?color=white&amp;moves=e2e4,e7e5&amp;time=blitz\"")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/leaks"))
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
        StubLeaksRepository leaksRepository() {
            return new StubLeaksRepository();
        }
    }
}
