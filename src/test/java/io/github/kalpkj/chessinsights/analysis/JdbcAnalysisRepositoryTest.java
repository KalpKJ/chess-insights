package io.github.kalpkj.chessinsights.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.engine.Evaluation;
import io.github.kalpkj.chessinsights.testsupport.TestData;

@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcAnalysisRepositoryTest {

    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired
    private JdbcTemplate jdbc;

    private AnalysisRepository repository;
    private long position;

    @BeforeEach
    void aPosition() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM positions");
        repository = new JdbcAnalysisRepository(jdbc);
        position = new TestData(jdbc).insertPosition("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -");
    }

    @Test
    void savesAnAnalysisAndReadsItBack() {
        Analysis analysis = new Analysis(position, "Stockfish 19", 18, NOON, List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(20)),
                new AnalysedMove("b1c3", "Nc3", 2, Evaluation.centipawns(10)),
                new AnalysedMove("d1h5", "Qh5", null, Evaluation.mateIn(-9))));

        repository.save(analysis);

        assertThat(repository.find(position)).contains(analysis);
    }

    @Test
    void findsNothingForAPositionNeverAnalysed() {
        assertThat(repository.find(position)).isEmpty();
    }

    @Test
    void replacesAnEarlierAnalysisOfThePosition() {
        repository.save(new Analysis(position, "Stockfish 18", 12, NOON, List.of(
                new AnalysedMove("f1c4", "Bc4", 1, Evaluation.centipawns(5)))));
        Analysis newer = new Analysis(position, "Stockfish 19", 18, NOON.plusSeconds(60), List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(20))));

        repository.save(newer);

        assertThat(repository.find(position)).contains(newer);
    }

    @Test
    void needsAnalysingUntilTheUsualMoveHasAnEvaluation() {
        assertThat(repository.needsAnalysis(position, "f1c4")).isTrue();

        repository.save(new Analysis(position, "Stockfish 19", 18, NOON, List.of(
                new AnalysedMove("g1f3", "Nf3", 1, Evaluation.centipawns(20)),
                new AnalysedMove("f1c4", "Bc4", null, Evaluation.centipawns(-30)))));

        assertThat(repository.needsAnalysis(position, "f1c4")).isFalse();
        assertThat(repository.needsAnalysis(position, null)).isFalse();
        // After another import the usual move can change: that one needs an evaluation too.
        assertThat(repository.needsAnalysis(position, "d2d4")).isTrue();
    }
}
