package io.github.kalpkj.chessinsights.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EvaluationTest {

    @Test
    void writesCentipawnsAsPawnsWithASign() {
        assertThat(Evaluation.centipawns(20).describe()).isEqualTo("+0.20");
        assertThat(Evaluation.centipawns(-145).describe()).isEqualTo("-1.45");
        assertThat(Evaluation.centipawns(0).describe()).isEqualTo("0.00");
    }

    @Test
    void writesMatesInWords() {
        assertThat(Evaluation.mateIn(3).describe()).isEqualTo("mate in 3");
        assertThat(Evaluation.mateIn(-2).describe()).isEqualTo("mated in 2");
    }

    @Test
    void ranksMatesAboveAndBelowEveryCentipawnScore() {
        assertThat(Evaluation.mateIn(1).asCentipawns()).isGreaterThan(Evaluation.mateIn(5).asCentipawns());
        assertThat(Evaluation.mateIn(5).asCentipawns()).isGreaterThan(Evaluation.centipawns(5_000).asCentipawns());
        assertThat(Evaluation.mateIn(-5).asCentipawns()).isLessThan(Evaluation.centipawns(-5_000).asCentipawns());
        assertThat(Evaluation.mateIn(-1).asCentipawns()).isLessThan(Evaluation.mateIn(-5).asCentipawns());
        assertThat(Evaluation.centipawns(37).asCentipawns()).isEqualTo(37);
    }

    @Test
    void holdsEitherCentipawnsOrAMateNeverBoth() {
        assertThatThrownBy(() -> new Evaluation(10, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Evaluation(null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Evaluation.mateIn(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
