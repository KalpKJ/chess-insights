package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesRegex;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;

/** Replaying one game on a board (#26), with stubs behind it. No database. */
@WebMvcTest(GameController.class)
@Import(GamePageTest.Stubs.class)
@RecordApplicationEvents
// No engine here, whatever local.properties says: the review is the analyser's job.
@TestPropertySource(properties = "stockfish.path=")
class GamePageTest {

    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";
    private static final String AFTER_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    /** Alice is Black, and won. */
    private static final Replay GAME = new Replay(7, "https://www.chess.com/game/live/7",
            Instant.parse("2026-10-02T22:05:06Z"), "blitz", "0-1", "resignation",
            "bob_test", 1500, "Alice_Test", 1480, "black",
            List.of(new ReplayMove(1, "e4", "e2e4", AFTER_E4), new ReplayMove(2, "e5", "e7e5", AFTER_E5)));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubGameReplayRepository games;

    @Autowired
    private ApplicationEvents events;

    @BeforeEach
    void aliceWasImported() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        games.willReturn(Optional.of(GAME));
    }

    @Test
    void showsTheGameAndItsBoardAtTheStart() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("bob_test")))
                .andExpect(content().string(containsString("1,500")))
                .andExpect(content().string(containsString("Alice_Test")))
                .andExpect(content().string(containsString("Win")))
                .andExpect(content().string(containsString("<svg")))
                .andExpect(content().string(containsString("The starting position. White to move.")))
                .andExpect(content().string(containsString("href=\"https://www.chess.com/game/live/7\"")));

        assertThat(games.askedForGame).isEqualTo(7);
    }

    @Test
    void drawsEachPieceFromItsImageWithAVersionedAddress() throws Exception {
        // Fantasy pieces (#84); the address carries a hash of the file, like the CSS (#28).
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(matchesRegex(
                        "(?s).*<image[^>]*href=\"/pieces/cburnett/wK-[0-9a-f]{32}\\.svg\".*")))
                .andExpect(content().string(matchesRegex(
                        "(?s).*<image[^>]*href=\"/pieces/cburnett/bN-[0-9a-f]{32}\\.svg\".*")))
                .andExpect(content().string(not(containsString("♟"))));
    }

    @Test
    void writesTheCoordinatesInsideTheBoard() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(containsString("viewBox=\"0 0 360 360\"")))
                .andExpect(content().string(containsString("class=\"coord rank\"")))
                .andExpect(content().string(containsString("class=\"coord file\"")));
    }

    @Test
    void opensFromThePlayersSide() throws Exception {
        // Alice is Black: h1 comes first (top left), so Black is at the bottom.
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(containsString("data-square=\"h1\"")))
                .andExpect(content().string(containsString("Flip the board")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/7?ply=0&amp;flip=true\"")));
    }

    @Test
    void showsEachPositionAtItsOwnAddress() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "1"))
                .andExpect(content().string(containsString("After 1. e4. Black to move.")))
                .andExpect(content().string(containsString("data-square=\"e4\" class=\"square light last-move\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/7?ply=0\" data-key=\"prev\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/games/7?ply=2\" data-key=\"next\"")));
    }

    @Test
    void offersNoWayBeforeTheStartOrPastTheEnd() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "0"))
                .andExpect(content().string(not(containsString("data-key=\"prev\""))));
        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "99"))
                .andExpect(content().string(containsString("After 1... e5. White to move.")))
                .andExpect(content().string(not(containsString("data-key=\"next\""))));
    }

    @Test
    void listsTheMovesEachLinkingToItsPosition() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "2"))
                .andExpect(content().string(stringContainsInOrder("<th scope=\"row\">1</th>",
                        "href=\"/players/Alice_Test/games/7?ply=1\"", ">e4<")))
                .andExpect(content().string(stringContainsInOrder("aria-current=\"step\"", ">e5<")));
    }

    @Test
    void announcesThePositionFromInsideTheCaption() throws Exception {
        // A <figcaption> may not take role="status" (Lighthouse, #28); a span inside it may.
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(matchesRegex("(?s).*<figcaption>\\s*<span role=\"status\">.*")));
    }

    @Test
    void stepsThroughTheGameWithASmallScript() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(matchesRegex("(?s).*<script type=\"module\" src=\"/js/replay-[0-9a-f]{32}\\.js\"></script>.*")));
    }

    // --- the review (#29 follow-up) ---

    private static final Replay REVIEWED = new Replay(7, "https://www.chess.com/game/live/7",
            Instant.parse("2026-10-02T22:05:06Z"), "blitz", "0-1", "resignation",
            "bob_test", 1500, "Alice_Test", 1480, "black",
            List.of(new ReplayMove(1, "e4", "e2e4", AFTER_E4, 30, -25, "e4", "e2e4"),
                    new ReplayMove(2, "e5", "e7e5", AFTER_E5, 25, 300, "c5", "c7c5")));

    @Test
    void marksEachMoveWithHowGoodItWas() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(stringContainsInOrder(">e4<", "class=\"quality best\"", "best")))
                .andExpect(content().string(stringContainsInOrder(">e5<", "class=\"quality blunder\"", "??", "blunder")));
    }

    @Test
    void saysWhatWasWrongWithTheMoveJustPlayed() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "2"))
                .andExpect(content().string(containsString("1... e5 was a blunder. Stockfish preferred c5.")));
    }

    @Test
    void countsEachSidesMistakes() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(stringContainsInOrder("Alice_Test", "1 blunder")));
    }

    @Test
    void marksHowGoodTheLastMoveWasOnTheBoardItself() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "2"))
                .andExpect(content().string(stringContainsInOrder("class=\"board-badge blunder\"", "??")));
        mvc.perform(get("/players/Alice_Test/games/7").param("ply", "1"))
                .andExpect(content().string(stringContainsInOrder("class=\"board-badge best\"", "✓")));
    }

    @Test
    void handsTheScriptedBoardEachMovesSign() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(containsString("\"quality\":\"blunder\",\"sign\":\"??\"")));
    }

    @Test
    void asksForAReviewWhenTheGameIsOpened() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"));

        assertThat(events.stream(GameOpened.class)).containsExactly(new GameOpened(7));
    }

    @Test
    void saysMovesArentJudgedWithoutStockfish() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(containsString("Moves aren’t judged here: Stockfish isn’t set up.")));
    }

    @Test
    void handsTheScriptedBoardEveryPosition() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7"))
                .andExpect(content().string(containsString("id=\"replay-steps\"")))
                .andExpect(content().string(containsString("/js/vendor/gchessboard-1.4.0/index.es")));
    }

    @Test
    void reloadsThePageOnceTheReviewIsDone() throws Exception {
        games.willReturn(Optional.of(REVIEWED));

        mvc.perform(get("/players/Alice_Test/games/7/review"))
                .andExpect(header().string("HX-Refresh", "true"));
    }

    @Test
    void saysHowFarTheReviewHasGot() throws Exception {
        mvc.perform(get("/players/Alice_Test/games/7/review"))
                .andExpect(content().string(containsString("Stockfish is reviewing this game: 0 of 2 moves")));
    }

    @Test
    void answersNotFoundForAGameThatIsNotThePlayers() throws Exception {
        games.willReturn(Optional.empty());

        mvc.perform(get("/players/Alice_Test/games/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("No such game")));
    }

    @Test
    void answersNotFoundForSomeoneNeverImported() throws Exception {
        mvc.perform(get("/players/bob_test/games/7"))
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
        StubGameReplayRepository gameReplayRepository() {
            return new StubGameReplayRepository();
        }
    }
}
