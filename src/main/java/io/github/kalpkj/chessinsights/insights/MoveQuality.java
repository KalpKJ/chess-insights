package io.github.kalpkj.chessinsights.insights;

/**
 * How good a move was (#29 follow-up), judged as Lichess does: by how much
 * of the mover's chance of winning it gave away. Winning chances, not
 * centipawns, so going from +8 to +6 pawns (still winning) costs little,
 * while going from 0 to −2 costs a lot.
 */
public enum MoveQuality {

    BEST("best", "✓"),
    GOOD("good", ""),
    INACCURACY("inaccuracy", "?!"),
    MISTAKE("mistake", "?"),
    BLUNDER("blunder", "??");

    private final String word;
    private final String sign;

    MoveQuality(String word, String sign) {
        this.word = word;
        this.sign = sign;
    }

    /**
     * @param before the position before the move, from the mover's side, in
     *               centipawns (a mate as Evaluation.asCentipawns counts it)
     * @param after  the position after it, from the opponent's side
     * @return how good it was, or null if either position isn't evaluated yet
     */
    public static MoveQuality of(String san, String uci, String bestUci, Integer before, Integer after) {
        if (before == null || after == null) {
            return null;
        }
        if (san.endsWith("#") || uci.equals(bestUci)) {
            return BEST;
        }
        double lost = winningChance(before) - winningChance(-after);
        if (lost >= 15) {
            return BLUNDER;
        }
        if (lost >= 10) {
            return MISTAKE;
        }
        return lost >= 5 ? INACCURACY : GOOD;
    }

    /** 0 to 100: Lichess's curve from centipawns to the chance of winning. */
    static double winningChance(int centipawns) {
        return 50 + 50 * (2 / (1 + Math.exp(-0.00368208 * centipawns)) - 1);
    }

    /** "blunder" */
    public String word() {
        return word;
    }

    /** "??", as written beside a move; empty for a plain good move. */
    public String sign() {
        return sign;
    }

    /** True for the three that lose something worth knowing about. */
    public boolean flaw() {
        return this == INACCURACY || this == MISTAKE || this == BLUNDER;
    }
}
