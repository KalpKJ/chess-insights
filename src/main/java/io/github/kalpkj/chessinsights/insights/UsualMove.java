package io.github.kalpkj.chessinsights.insights;

/**
 * The move a player played most often from a position.
 *
 * @param games in how many of their games they played it there
 * @param loss  the centipawns it gives up against the engine's best move
 *              there (0 if it is the best), or null if the position hasn't
 *              been analysed (#80)
 */
public record UsualMove(String san, String uci, int games, Integer loss) {

    /**
     * More than this many centipawns (0.3 pawns) below the best move is a
     * mistake worth drilling; this many or fewer is fine (#29).
     */
    public static final int MISTAKE_CENTIPAWNS = 30;

    /** A move the engine hasn't judged yet. */
    public UsualMove(String san, String uci, int games) {
        this(san, uci, games, null);
    }

    /** True if the engine judged it within {@link #MISTAKE_CENTIPAWNS} of the best. */
    public boolean fine() {
        return loss != null && loss <= MISTAKE_CENTIPAWNS;
    }

    /** True if the engine judged it more than {@link #MISTAKE_CENTIPAWNS} worse than the best. */
    public boolean mistake() {
        return isMistake(loss);
    }

    static boolean isMistake(Integer loss) {
        return loss != null && loss > MISTAKE_CENTIPAWNS;
    }
}
