package io.github.kalpkj.chessinsights.insights;

/**
 * One move of a game being replayed, and the position it leads to.
 *
 * @param fen the position after the move, in the chess_fen format
 */
public record ReplayMove(int ply, String san, String uci, String fen) {

    /** "1. e4" for White's moves, "e5" for Black's, as in a move list. */
    public String label() {
        return new TreeStep(ply, san, uci).label();
    }

    /** "1. e4" or "1... e5": a move named on its own, with its number either way. */
    public String named() {
        int number = (ply + 1) / 2;
        return ply % 2 == 1 ? number + ". " + san : number + "... " + san;
    }
}
