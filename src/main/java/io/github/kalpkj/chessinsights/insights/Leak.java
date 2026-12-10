package io.github.kalpkj.chessinsights.insights;

/**
 * A position, with the player to move, where they score below their overall
 * score with that colour (#23).
 *
 * @param line      a line of moves that reaches it (from one of the games)
 * @param games     how many of the player's games reached it
 * @param points    the points they scored in those games (a win 1, a draw ½)
 * @param overall   their overall score with that colour, as a fraction (0.5 = 50%)
 * @param usualMove the move they played most often there, or null if every game ended there
 * @param gameId    the newest game that reached it: {@code line} is that game's moves up to there
 */
public record Leak(String color, Line line, int games, double points, double overall, UsualMove usualMove,
        long gameId) {

    /** Where in that game it reached the position, so its replay opens there (#26). */
    public int ply() {
        return line.steps().size();
    }

    /** The score in this position, as a percentage. */
    public double score() {
        return points * 100 / games;
    }

    /** True if the score here comes from fewer than {@link Tally#FEW_GAMES} games. */
    public boolean fewGames() {
        return games < Tally.FEW_GAMES;
    }

    /** The overall score with this colour, as a percentage. */
    public double overallScore() {
        return overall * 100;
    }

    /** How far below the overall score, in percentage points. */
    public double drop() {
        return overallScore() - score();
    }

    /**
     * The points lost against the overall score: games × (overall − score).
     * 20 games at 30% instead of 50% score 6 points instead of 10: a cost of 4.
     */
    public double cost() {
        return games * overall - points;
    }
}
