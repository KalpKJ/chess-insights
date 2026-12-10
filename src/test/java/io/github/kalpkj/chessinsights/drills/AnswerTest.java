package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.analysis.AnalysedMove;
import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.engine.Evaluation;

/** Right is one of the engine's top 3 moves and within 0.3 pawns of its best (#29). */
class AnswerTest {

    private static final AnalysedMove NF3 = new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(45));
    private static final AnalysedMove NC3 = new AnalysedMove("b1c3", "Nc3", 2, Evaluation.centipawns(15));
    private static final AnalysedMove BC4 = new AnalysedMove("f1c4", "Bc4", 3, Evaluation.centipawns(14));
    private static final AnalysedMove QH5 = new AnalysedMove("d1h5", "Qh5", null, Evaluation.centipawns(-20));
    private static final Analysis ANALYSIS = new Analysis(1, "Stockfish 19", 18, Instant.EPOCH,
            List.of(NF3, NC3, BC4, QH5));

    @Test
    void theBestMoveIsRight() {
        Answer answer = Answer.judge(ANALYSIS, "g1f3", "Nf3", "d1h5");

        assertThat(answer.right()).isTrue();
        assertThat(answer.best()).isEqualTo(NF3);
        assertThat(answer.yours()).isEqualTo(NF3);
    }

    @Test
    void anotherTopThreeMoveWithinThirtyCentipawnsIsRight() {
        assertThat(Answer.judge(ANALYSIS, "b1c3", "Nc3", "d1h5").right()).isTrue();  // 30 below
    }

    @Test
    void aTopThreeMoveMoreThanThirtyBelowIsWrong() {
        assertThat(Answer.judge(ANALYSIS, "f1c4", "Bc4", "d1h5").right()).isFalse(); // 31 below
    }

    @Test
    void aMoveOutsideTheTopThreeIsWrongEvenIfItWasEvaluated() {
        Answer answer = Answer.judge(ANALYSIS, "d1h5", "Qh5", "d1h5");

        assertThat(answer.right()).isFalse();
        assertThat(answer.yours()).isEqualTo(QH5);
    }

    @Test
    void aMoveTheEngineNeverJudgedIsWrongAndHasNoEvaluation() {
        Answer answer = Answer.judge(ANALYSIS, "a2a3", "a3", "d1h5");

        assertThat(answer.right()).isFalse();
        assertThat(answer.yours()).isNull();
        assertThat(answer.san()).isEqualTo("a3");
    }

    @Test
    void bringsTheUsualMovesEvaluationAlong() {
        assertThat(Answer.judge(ANALYSIS, "g1f3", "Nf3", "d1h5").usual()).isEqualTo(QH5);
        assertThat(Answer.judge(ANALYSIS, "g1f3", "Nf3", null).usual()).isNull();
    }
}
