package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import io.github.kalpkj.chessinsights.analysis.AnalysedMove;
import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.insights.Line;
import io.github.kalpkj.chessinsights.insights.TreeStep;
import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.StubImportedPlayerRepository;
import io.github.kalpkj.chessinsights.web.OwnerPassword;

/** A drill online, with an owner set (#32): a visitor's answer is judged but not saved. */
@WebMvcTest(DrillsController.class)
@Import(DrillPageTest.Stubs.class)
class DrillVisitorPageTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @DynamicPropertySource
    static void anOwner(DynamicPropertyRegistry registry) {
        OwnerPassword.set(registry);
    }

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

    @BeforeEach
    void aliceHasOneCard() {
        players.willReturn(new ImportedPlayer("Alice_Test", 13, Instant.parse("2026-11-15T12:00:00Z"),
                Instant.parse("2026-11-30T12:00:00Z"), Instant.parse("2026-12-02T12:00:00Z")));
        drills.willReturn(new Drill(7, "white", new Line(3, AFTER_E4_E5, "King's Pawn Game",
                List.of(new TreeStep(1, "e4", "e2e4"), new TreeStep(2, "e5", "e7e5"))), null));
        analyses.willReturn(new Analysis(3, "Stockfish 19", 18, Instant.EPOCH, List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(45)))));
        schedule.cards.clear();
        schedule.answers.clear();
        schedule.card(7, 4.0, 1, LocalDate.parse("2026-12-10"));
    }

    @Test
    void judgesAVisitorsAnswerWithoutSavingIt() throws Exception {
        mvc.perform(post("/players/Alice_Test/drills/7").with(csrf()).param("move", "g1f3"))
                .andExpect(redirectedUrl("/players/Alice_Test/drills/7?move=g1f3"));

        assertThat(schedule.answers).isEmpty();
        assertThat(schedule.cards.get(7L).box).isEqualTo(1);
    }

    @Test
    void tellsAVisitorTheirAnswerIsntSaved() throws Exception {
        mvc.perform(get("/players/Alice_Test/drills/7").param("move", "g1f3"))
                .andExpect(content().string(containsString("Answers are saved only for the owner, signed in.")));
    }

    @Test
    void savesTheSignedInOwnersAnswer() throws Exception {
        mvc.perform(post("/players/Alice_Test/drills/7").with(csrf()).with(user(OwnerPassword.USERNAME).roles("OWNER"))
                .param("move", "g1f3"));

        assertThat(schedule.answers).hasSize(1);
    }
}
