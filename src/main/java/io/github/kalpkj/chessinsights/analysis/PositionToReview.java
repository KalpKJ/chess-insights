package io.github.kalpkj.chessinsights.analysis;

/** A position of a game that Stockfish hasn't evaluated yet. */
public record PositionToReview(long positionId, String fen) {
}
