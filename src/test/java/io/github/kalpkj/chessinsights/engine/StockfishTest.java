package io.github.kalpkj.chessinsights.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The real Stockfish, to check that UciEngine and the program understand
 * each other. Skipped (not failed) on a machine without Stockfish: CI sets
 * STOCKFISH_PATH, and locally the path comes from local.properties.
 */
class StockfishTest {

    private static UciEngine engine;

    @BeforeAll
    static void start() throws IOException {
        String path = stockfishPath();
        assumeTrue(path != null && Files.isExecutable(Path.of(path)), "Stockfish isn't installed here");
        engine = new UciEngine(ProcessUciChannel.start(path));
    }

    @AfterAll
    static void stop() {
        if (engine != null) {
            engine.close();
        }
    }

    @Test
    void namesItself() {
        assertThat(engine.name()).startsWith("Stockfish");
    }

    @Test
    void findsThreeSensibleMovesAfterOneE4E5() {
        List<EngineMove> moves = engine.topMoves("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -", 3, 12);

        assertThat(moves).extracting(EngineMove::rank).containsExactly(1, 2, 3);
        assertThat(moves).extracting(EngineMove::uci).contains("g1f3");
        assertThat(moves.get(0).evaluation().asCentipawns()).isBetween(-100, 100);
    }

    @Test
    void findsAMateInOne() {
        // Scholar's mate, one move early: Qxf7 is mate.
        String fen = "r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq -";

        List<EngineMove> moves = engine.topMoves(fen, 1, 8);

        assertThat(moves).containsExactly(new EngineMove(1, "h5f7", Evaluation.mateIn(1)));
    }

    @Test
    void scoresANamedMoveBelowTheBestOne() {
        // After 1.e4 e5, a plainly bad move: 2.Ke2.
        String fen = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

        Evaluation best = engine.topMoves(fen, 1, 12).get(0).evaluation();
        Evaluation kingWalk = engine.evaluate(fen, "e1e2", 12);

        assertThat(kingWalk.asCentipawns()).isLessThan(best.asCentipawns());
    }

    private static String stockfishPath() throws IOException {
        String fromEnvironment = System.getenv("STOCKFISH_PATH");
        if (fromEnvironment != null && !fromEnvironment.isBlank()) {
            return fromEnvironment;
        }
        Path local = Path.of("local.properties");
        if (!Files.exists(local)) {
            return null;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(local)) {
            properties.load(in);
        }
        return properties.getProperty("stockfish.path");
    }
}
