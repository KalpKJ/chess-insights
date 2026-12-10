package io.github.kalpkj.chessinsights.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class UciEngineTest {

    // After 1.e4 e5, as stored: four FEN fields, without the move counters.
    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";

    @Test
    void introducesItselfAndLearnsTheEngineName() {
        ScriptedUciChannel channel = new ScriptedUciChannel();

        UciEngine engine = new UciEngine(channel);

        assertThat(channel.sent).startsWith("uci");
        assertThat(engine.name()).isEqualTo("Stockfish 19");
    }

    @Test
    void asksForTheTopMovesOfAPositionAtADepth() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go", "bestmove g1f3");
        UciEngine engine = new UciEngine(channel);

        engine.topMoves(AFTER_E4_E5, 3, 18);

        assertThat(channel.sent).containsSubsequence(
                "setoption name MultiPV value 3",
                "isready",
                "position fen " + AFTER_E4_E5 + " 0 1",
                "go depth 18");
    }

    @Test
    void readsEachMovesLastScoreInRankOrder() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go",
                "info string NNUE evaluation using nn-1c0000000000.nnue",
                "info depth 1 seldepth 2 multipv 1 score cp 50 nodes 20 pv d2d4",
                "info depth 17 seldepth 30 multipv 1 score cp 22 nodes 900000 pv g1f3 b8c6",
                "info depth 18 currmove b1c3 currmovenumber 2",
                "info depth 18 seldepth 34 multipv 1 score cp 20 nodes 979965 pv g1f3 b8c6 f1b5",
                "info depth 18 seldepth 27 multipv 2 score cp 10 nodes 979965 pv b1c3 g8f6",
                "info depth 18 seldepth 29 multipv 3 score cp 7 nodes 979965 pv f1c4 g8f6",
                "bestmove g1f3 ponder b8c6");
        UciEngine engine = new UciEngine(channel);

        List<EngineMove> moves = engine.topMoves(AFTER_E4_E5, 3, 18);

        assertThat(moves).containsExactly(
                new EngineMove(1, "g1f3", Evaluation.centipawns(20)),
                new EngineMove(2, "b1c3", Evaluation.centipawns(10)),
                new EngineMove(3, "f1c4", Evaluation.centipawns(7)));
    }

    @Test
    void readsMates() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go",
                "info depth 5 multipv 1 score mate 1 pv h5f7",
                "info depth 5 multipv 2 score mate -2 pv f3g5",
                "bestmove h5f7");
        UciEngine engine = new UciEngine(channel);

        List<EngineMove> moves = engine.topMoves(AFTER_E4_E5, 2, 5);

        assertThat(moves).extracting(EngineMove::evaluation)
                .containsExactly(Evaluation.mateIn(1), Evaluation.mateIn(-2));
    }

    @Test
    void ignoresScoresThatAreOnlyBounds() {
        // While searching, the engine may report "at least" or "at most" a
        // score; only an exact one is the move's evaluation.
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go",
                "info depth 18 multipv 1 score cp 20 pv g1f3",
                "info depth 19 multipv 1 score cp 45 lowerbound pv g1f3",
                "info depth 19 multipv 1 score cp 1 upperbound pv g1f3",
                "bestmove g1f3");
        UciEngine engine = new UciEngine(channel);

        assertThat(engine.topMoves(AFTER_E4_E5, 1, 19))
                .containsExactly(new EngineMove(1, "g1f3", Evaluation.centipawns(20)));
    }

    @Test
    void findsNoMovesWhereThereAreNone() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go",
                "info depth 0 score mate 0",
                "bestmove (none)");
        UciEngine engine = new UciEngine(channel);

        assertThat(engine.topMoves("7k/5Q2/6K1/8/8/8/8/8 b - -", 3, 18)).isEmpty();
    }

    @Test
    void evaluatesOneNamedMove() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go",
                "info depth 18 multipv 1 score cp -35 pv f1c4 g8f6",
                "bestmove f1c4");
        UciEngine engine = new UciEngine(channel);

        Evaluation evaluation = engine.evaluate(AFTER_E4_E5, "f1c4", 18);

        assertThat(evaluation).isEqualTo(Evaluation.centipawns(-35));
        assertThat(channel.sent).containsSubsequence(
                "setoption name MultiPV value 1",
                "position fen " + AFTER_E4_E5 + " 0 1",
                "go depth 18 searchmoves f1c4");
    }

    @Test
    void passesAFullFenOnUnchanged() {
        ScriptedUciChannel channel = new ScriptedUciChannel().on("go", "bestmove e2e4");
        UciEngine engine = new UciEngine(channel);

        engine.topMoves("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", 1, 10);

        assertThat(channel.sent).contains("position fen rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    @Test
    void saysSoIfTheEngineStopsAnswering() {
        // No reply to "go": the program has died or hung up.
        UciEngine engine = new UciEngine(new ScriptedUciChannel());

        assertThatThrownBy(() -> engine.topMoves(AFTER_E4_E5, 3, 18))
                .isInstanceOf(EngineException.class)
                .hasMessageContaining("stopped answering");
    }

    @Test
    void refusesAnythingButAUciMove() {
        UciEngine engine = new UciEngine(new ScriptedUciChannel());

        assertThatThrownBy(() -> engine.evaluate(AFTER_E4_E5, "Nf3", 18))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tellsTheProgramToQuitWhenClosed() {
        ScriptedUciChannel channel = new ScriptedUciChannel();
        UciEngine engine = new UciEngine(channel);

        engine.close();

        assertThat(channel.sent).endsWith("quit");
        assertThat(channel.closed).isTrue();
    }
}
