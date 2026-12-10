package io.github.kalpkj.chessinsights.analysis;

import io.github.kalpkj.chessinsights.engine.Evaluation;

/**
 * A move the engine judged in a position.
 *
 * @param rank 1 to 3 for its first to third choice; null for a move it
 *             evaluated on its own (a usual move that isn't among the best)
 */
public record AnalysedMove(String uci, String san, Integer rank, Evaluation evaluation) {
}
