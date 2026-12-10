package io.github.kalpkj.chessinsights.engine;

/**
 * How good a position is for the side to move, as an engine judges it:
 * either centipawns (hundredths of a pawn; +20 means a fifth of a pawn
 * better) or a forced mate in so many moves (negative: being mated).
 * Exactly one of the two is set.
 */
public record Evaluation(Integer centipawns, Integer mate) {

    // Any mate outranks any centipawn score; a nearer mate outranks a further one.
    private static final int MATE = 100_000;

    public Evaluation {
        if ((centipawns == null) == (mate == null)) {
            throw new IllegalArgumentException("An evaluation is either centipawns or a mate, not both or neither");
        }
        if (mate != null && mate == 0) {
            throw new IllegalArgumentException("Mate in 0 means the game is over: there is nothing to evaluate");
        }
    }

    public static Evaluation centipawns(int centipawns) {
        return new Evaluation(centipawns, null);
    }

    public static Evaluation mateIn(int moves) {
        return new Evaluation(null, moves);
    }

    /** One number to compare evaluations by: centipawns, with mates far above or below. */
    public int asCentipawns() {
        if (centipawns != null) {
            return centipawns;
        }
        return mate > 0 ? MATE - mate : -MATE - mate;
    }

    /** "+0.20", "-1.45", "mate in 3" or "mated in 2". */
    public String describe() {
        if (mate != null) {
            return mate > 0 ? "mate in " + mate : "mated in " + -mate;
        }
        if (centipawns == 0) {
            return "0.00";
        }
        return String.format("%+.2f", centipawns / 100.0);
    }
}
