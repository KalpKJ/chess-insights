package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.insights.LeakPosition;

class LeakAnalyserTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final String AFTER_E4_C5 = "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    private final List<LeakPosition> leaks = new ArrayList<>();
    private final FakeAnalysisRepository analyses = new FakeAnalysisRepository();
    private final List<Runnable> handedToExecutor = new ArrayList<>();
    private final List<Object> announced = new ArrayList<>();
    private FakeEngine engine;
    private LeakAnalyser analyser;

    @BeforeEach
    void anEngineThatKnowsTwoPositions() {
        engine = new FakeEngine()
                .knows(AFTER_E4_E5,
                        new EngineMove(1, "g1f3", Evaluation.centipawns(20)),
                        new EngineMove(2, "b1c3", Evaluation.centipawns(10)),
                        new EngineMove(3, "f1c4", Evaluation.centipawns(7)))
                .knows(AFTER_E4_C5,
                        new EngineMove(1, "g1f3", Evaluation.centipawns(30)),
                        new EngineMove(2, "b1c3", Evaluation.centipawns(25)),
                        new EngineMove(3, "c2c3", Evaluation.centipawns(22)));
        analyser = analyserWith(engine);
    }

    @Test
    void savesTheTopThreeMovesOfEachLeakWithTheirNotation() {
        leaks.add(leak(1, AFTER_E4_E5, "f1c4"));

        int analysed = analyser.analyseWaiting();

        assertThat(analysed).isEqualTo(1);
        assertThat(analyses.find(1)).contains(new Analysis(1, "Fakefish 1", LeakAnalyser.DEPTH, NOON, List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(20)),
                new AnalysedMove("b1c3", "Nc3", 2, Evaluation.centipawns(10)),
                new AnalysedMove("f1c4", "Bc4", 3, Evaluation.centipawns(7)))));
        assertThat(engine.asked).containsExactly("top 3 at depth 18: " + AFTER_E4_E5);
    }

    @Test
    void alsoEvaluatesTheUsualMoveWhenItIsntAmongTheBest() {
        leaks.add(leak(1, AFTER_E4_E5, "d1h5"));

        analyser.analyseWaiting();

        assertThat(analyses.find(1).orElseThrow().moves())
                .endsWith(new AnalysedMove("d1h5", "Qh5", null, Evaluation.centipawns(-50)));
        assertThat(engine.asked).contains("evaluate d1h5 at depth 18: " + AFTER_E4_E5);
    }

    @Test
    void goesThroughTheLeaksInTheOrderGivenAndSkipsThoseAlreadyDone() {
        leaks.add(leak(2, AFTER_E4_C5, "g1f3"));
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));
        analyser.analyseWaiting();
        engine.asked.clear();

        int again = analyser.analyseWaiting();

        assertThat(again).isZero();
        assertThat(engine.asked).isEmpty();
        assertThat(analyses.saved.keySet()).containsExactly(2L, 1L);
    }

    @Test
    void analysesAPositionTwiceOnlyOnceInOneRun() {
        // The same position can be a leak for two players.
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));

        assertThat(analyser.analyseWaiting()).isEqualTo(1);
    }

    @Test
    void stopsAtTheFirstEngineFailureKeepingWhatItHad() {
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));
        leaks.add(leak(2, AFTER_E4_C5, "g1f3"));
        engine.failOn = AFTER_E4_C5;

        int analysed = analyser.analyseWaiting();

        assertThat(analysed).isEqualTo(1);
        assertThat(analyses.saved).containsOnlyKeys(1L);
    }

    @Test
    void doesNothingWithoutAnEngine() {
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));

        assertThat(analyserWith(null).analyseWaiting()).isZero();
        assertThat(analyses.saved).isEmpty();
    }

    @Test
    void analysesInTheBackgroundWhenTheLeaksChange() {
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));

        analyser.positionResultsRefreshed();

        assertThat(analyses.saved).isEmpty(); // not yet: it was only handed over
        assertThat(handedToExecutor).hasSize(1);
        handedToExecutor.get(0).run();
        assertThat(analyses.saved).containsOnlyKeys(1L);
    }

    @Test
    void analysesInTheBackgroundOnceTheAppHasStarted() {
        analyser.appStarted();

        assertThat(handedToExecutor).hasSize(1);
    }

    @Test
    void announcesWhenItsDoneSoCardsCanBeMade() {
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));

        analyser.analyseWaiting();

        assertThat(announced).containsExactly(new LeaksAnalysed());
    }

    @Test
    void announcesEvenWithNothingToAnalyseOrNoEngine() {
        // Cards can still be made from analyses saved earlier.
        analyser.analyseWaiting();
        leaks.add(leak(1, AFTER_E4_E5, "g1f3"));
        analyserWith(null).analyseWaiting();

        assertThat(announced).hasSize(2);
    }

    private LeakAnalyser analyserWith(FakeEngine anEngine) {
        Executor holding = handedToExecutor::add;
        return new LeakAnalyser(() -> leaks, analyses, () -> anEngine, holding, Clock.fixed(NOON, ZoneOffset.UTC),
                announced::add);
    }

    /** A leak of player 7 as White; the analyser only reads its position and usual move. */
    private static LeakPosition leak(long positionId, String fen, String usualUci) {
        return new LeakPosition(7, "white", positionId, fen, usualUci, null);
    }
}
