package io.github.kalpkj.chessinsights.engine;

import java.util.List;

/**
 * A chess engine: a program that searches a position and judges its moves.
 * Positions are FEN, moves UCI ("g1f3"), evaluations from the side to move's
 * point of view. {@code depth} is how many half-moves ahead it searches.
 */
public interface Engine {

    /** The program's name and version, saved beside each analysis. */
    String name();

    /** Up to {@code count} best moves, best first (fewer if there aren't that many). */
    List<EngineMove> topMoves(String fen, int count, int depth);

    /** How good one particular move is, even if it isn't among the best. */
    Evaluation evaluate(String fen, String uci, int depth);
}
