package io.github.kalpkj.chessinsights.insights;

/**
 * One move of a game being replayed, the position it leads to, and, once the
 * game is reviewed, what Stockfish made of it (#29 follow-up).
 *
 * @param fen     the position after the move, in the chess_fen format
 * @param before  the position before it, from the mover's side, in
 *                centipawns; null until reviewed
 * @param after   the position after it, from the opponent's side; null until reviewed
 * @param bestSan Stockfish's best move instead, or null until reviewed
 */
public record ReplayMove(int ply, String san, String uci, String fen, Integer before, Integer after,
        String bestSan, String bestUci) {

    /** A move not reviewed yet. */
    public ReplayMove(int ply, String san, String uci, String fen) {
        this(ply, san, uci, fen, null, null, null, null);
    }

    /** "1. e4" for White's moves, "e5" for Black's, as in a move list. */
    public String label() {
        return new TreeStep(ply, san, uci).label();
    }

    /** "1. e4" or "1... e5": a move named on its own, with its number either way. */
    public String named() {
        int number = (ply + 1) / 2;
        return ply % 2 == 1 ? number + ". " + san : number + "... " + san;
    }

    /** The move's number, as in "1. e4 e5": both are move 1. */
    public int number() {
        return (ply + 1) / 2;
    }

    public boolean white() {
        return ply % 2 == 1;
    }

    /** How good it was, or null until the game is reviewed. */
    public MoveQuality quality() {
        return MoveQuality.of(san, uci, bestUci, before, after);
    }

    /** One sentence about it for the page, or null until reviewed. */
    public String note() {
        MoveQuality quality = quality();
        if (quality == null) {
            return null;
        }
        return switch (quality) {
            case BEST -> named() + " was the best move.";
            case GOOD -> named() + " was a good move" + (bestSan == null ? "." : "; Stockfish preferred " + bestSan + ".");
            default -> named() + " was " + (quality == MoveQuality.INACCURACY ? "an " : "a ") + quality.word()
                    + "." + (bestSan == null ? "" : " Stockfish preferred " + bestSan + ".");
        };
    }
}
