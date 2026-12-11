package io.github.kalpkj.chessinsights.drills;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.analysis.AnalysedMove;
import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.insights.Line;
import io.github.kalpkj.chessinsights.insights.TreeStep;
import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;
import io.github.kalpkj.chessinsights.insights.Streak;

/** The drill pages, with stubs behind them. No database. */
@WebMvcTest(DrillsController.class)
@Import(DrillPageTest.Stubs.class)
class DrillPageTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final Drill CARD = new Drill(7, "white",
            new Line(3, AFTER_E4_E5, "King's Pawn Game", List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5"))),
            new UsualResult("Qh5", "d1h5", 3, 0.0));

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StubImportedPlayerRepository players;

    @Autowired
    private StubDrillRepository drills;

    @Autowired
    private StubAnalysisRepository analyses;

    @Autowired
    private FakeScheduleRepository schedule;

    private static final LocalDate TODAY = LocalDate.parse("2026-12-10");

    @BeforeEach
    void aliceHasOneCard() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        drills.willReturn(CARD);
        schedule.cards.clear();
        schedule.answers.clear();
        analyses.willReturn(new Analysis(3, "Stockfish 19", 18, Instant.EPOCH, List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(45)),
                new AnalysedMove("b1c3", "Nc3", 2, Evaluation.centipawns(15)),
                new AnalysedMove("f1c4", "Bc4", 3, Evaluation.centipawns(14)),
                new AnalysedMove("d1h5", "Qh5", null, Evaluation.centipawns(-20)))));
    }

    // --- the list ---

    @Test
    void listsThePlayersCards() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1. e4 e5")))
                .andExpect(content().string(containsString("King&#39;s Pawn Game")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/drills/7\"")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/drills\" aria-current=\"page\"")));
    }

    @Test
    void saysWhenThereAreNoCardsYet() throws Exception {
        drills.willReturn();

        mvc.perform(get("/players/Alice_Test/drills"))
                .andExpect(content().string(containsString("No cards yet")));
    }

    @Test
    void showsThePracticeStreakAboveTheCards() throws Exception {
        schedule.streak = new Streak(2, 5);

        mvc.perform(get("/players/Alice_Test/drills"))
                .andExpect(content().string(containsString("2-day practice streak, longest 5 days")));
    }

    // --- a card ---

    @Test
    void showsTheCardsPositionWithEverySquareAButton() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1>Find a better move</h1>")))
                .andExpect(content().string(containsString("White to play")))
                .andExpect(content().string(containsString("1. e4 e5")))
                .andExpect(content().string(containsString("King&#39;s Pawn Game")))
                .andExpect(content().string(stringContainsInOrder(
                        "aria-label=\"g1, white knight\"", "name=\"move\"", "value=\"g1\"")))
                .andExpect(content().string(stringContainsInOrder("aria-label=\"d4, empty\"", "disabled")));
    }

    @Test
    void preparesTheDraggableBoardForTheScript() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7"))
                .andExpect(content().string(containsString("data-fen=\"" + AFTER_E4_E5 + "\"")))
                .andExpect(content().string(containsString("data-orientation=\"white\"")))
                .andExpect(content().string(containsString("&quot;g1&quot;:[&quot;e2&quot;,&quot;f3&quot;,&quot;h3&quot;]")))
                .andExpect(content().string(containsString("/js/vendor/gchessboard-1.4.0/index.es")))
                .andExpect(content().string(containsString("/js/drill")));
    }

    @Test
    void afterAPieceIsChosenOffersWhereItCanGo() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "g1"))
                .andExpect(content().string(containsString("Moving the knight on g1")))
                .andExpect(content().string(containsString("value=\"g1f3\"")))
                .andExpect(content().string(containsString("aria-pressed=\"true\"")));
    }

    @Test
    void saysAnIllegalMoveIsIllegalAndLetsThePlayerTryAgain() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "g1g3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("That isn’t a legal move here. Try another.")))
                .andExpect(content().string(stringContainsInOrder("aria-label=\"g1, white knight\"", "value=\"g1\"")));
    }

    // --- the answer ---

    @Test
    void saysARightAnswerIsRightAndShowsTheBestAndTheUsualMove() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "b1c3"))
                .andExpect(content().string(containsString("Right: Nc3 is one of the best moves here.")))
                .andExpect(content().string(stringContainsInOrder("Your move", "Nc3", "+0.15")))
                .andExpect(content().string(stringContainsInOrder("Stockfish’s best", "Nf3", "+0.45")))
                .andExpect(content().string(stringContainsInOrder("Your usual move", "Qh5", "-0.20",
                        "3 games", "scoring 0%")))
                .andExpect(content().string(not(containsString("name=\"move\""))));
    }

    @Test
    void saysAWrongAnswerIsWrongAndOffersAnotherTry() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "a2a3"))
                .andExpect(content().string(containsString("Not this time: a3 isn’t one of the best moves here.")))
                .andExpect(content().string(stringContainsInOrder("Your move", "a3", "not among Stockfish’s top 3")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/drills/7\"")));
    }

    // --- answering is saved (#30) ---

    @Test
    void theButtonBoardSendsTheFinalMoveThroughAPostFormWithItsToken() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "g1"))
                .andExpect(content().string(stringContainsInOrder("form=\"drill-answer\"", "value=\"g1f3\"")))
                .andExpect(content().string(stringContainsInOrder("<form id=\"drill-answer\" method=\"post\"",
                        "name=\"_csrf\"")))
                .andExpect(content().string(containsString("<meta name=\"_csrf\"")));
    }

    @Test
    void savesALegalAnswerThenShowsTheVerdict() throws Exception {
        schedule.card(7, 4.0, 1, TODAY);

        mvc.perform(post("/players/Alice_Test/drills/7").with(csrf()).param("move", "b1c3"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/players/Alice_Test/drills/7?move=b1c3"));

        assertThat(schedule.answers).singleElement().asString().startsWith("7 b1c3 right");
        assertThat(schedule.cards.get(7L).box).isEqualTo(2);
    }

    @Test
    void savesNothingForAnIllegalMove() throws Exception {
        schedule.card(7, 4.0, 1, TODAY);

        mvc.perform(post("/players/Alice_Test/drills/7").with(csrf()).param("move", "g1g3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("That isn’t a legal move here. Try another.")));

        assertThat(schedule.answers).isEmpty();
    }

    // --- due today (#30) ---

    @Test
    void listsTheCardsDueToday() throws Exception {
        schedule.card(7, 4.0, 1, TODAY);

        mvc.perform(get("/players/Alice_Test/drills/due"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 card due today")))
                .andExpect(content().string(containsString("href=\"/players/Alice_Test/drills/7\"")))
                .andExpect(content().string(containsString("1. e4 e5")));
    }

    @Test
    void saysWhenNothingIsDue() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/due"))
                .andExpect(content().string(containsString("Nothing due today")));
    }

    @Test
    void leadsOnToTheNextDueCardAfterAnAnswer() throws Exception {
        drills.willReturn(CARD, new Drill(8, "black", CARD.line(), null));
        schedule.card(7, 4.0, 2, TODAY.plusDays(2)).card(8, 2.0, 1, TODAY);

        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "b1c3"))
                .andExpect(content().string(stringContainsInOrder("href=\"/players/Alice_Test/drills/8\"", "Next card")))
                .andExpect(content().string(containsString("1 more due today")));
    }

    @Test
    void saysSoForACardThatIsntThere() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/8"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("No such card")));
    }

    @TestConfiguration
    static class Stubs {

        @Bean
        StubImportedPlayerRepository importedPlayerRepository() {
            return new StubImportedPlayerRepository();
        }

        @Bean
        StubDrillRepository drillRepository() {
            return new StubDrillRepository();
        }

        @Bean
        StubAnalysisRepository analysisRepository() {
            return new StubAnalysisRepository();
        }

        @Bean
        FakeScheduleRepository scheduleRepository() {
            return new FakeScheduleRepository();
        }

        @Bean
        DrillScheduler drillScheduler(FakeScheduleRepository schedule) {
            return new DrillScheduler(schedule, Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
                    ZoneOffset.UTC);
        }
    }
}
