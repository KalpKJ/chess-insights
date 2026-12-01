package io.github.kalpkj.chessinsights.importing;

/**
 * One half-move of a game, with the positions around it.
 *
 * @param ply       1 for White's first move, 2 for Black's reply, ...
 * @param fenBefore the position before the move, in the chess_fen format
 *                  (no move counters; en passant square only if a capture is possible)
 * @param uci       the move as from-square, to-square and promotion, e.g. "e7e8q"
 * @param san       the move as people write it, e.g. "e8=Q+"
 * @param fenAfter  the position after the move, in the chess_fen format
 */
public record PlayedMove(int ply, String fenBefore, String uci, String san, String fenAfter) {
}
