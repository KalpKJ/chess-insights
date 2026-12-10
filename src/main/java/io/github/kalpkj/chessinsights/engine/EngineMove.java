package io.github.kalpkj.chessinsights.engine;

/** One of an engine's best moves: 1 is its first choice, then 2, 3... */
public record EngineMove(int rank, String uci, Evaluation evaluation) {
}
