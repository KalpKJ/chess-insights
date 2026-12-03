package io.github.kalpkj.chessinsights.insights;

/**
 * One move along a line from the starting position.
 *
 * @param ply 1 for White's first move, 2 for Black's reply, ...
 * @param san the move as people read it, e.g. "Nf3"
 * @param uci the move as the address carries it, e.g. "g1f3"
 */
public record TreeStep(int ply, String san, String uci) {

    /** "1. e4" for White's moves, "e5" for Black's, as moves are written down. */
    public String label() {
        return ply % 2 == 1 ? (ply + 1) / 2 + ". " + san : san;
    }
}
