package io.github.kalpkj.chessinsights.insights;

/**
 * A player's results with one colour in one time control.
 *
 * @param color     "white" or "black"
 * @param timeClass "bullet", "blitz", "rapid" or "daily"
 */
public record ResultRow(String color, String timeClass, int games, int wins, int draws, int losses) {

    /** The chess score as a percentage: a win counts 1, a draw ½. */
    public double score() {
        return (wins + draws / 2.0) * 100 / games;
    }

    /** Wins, draws and losses as whole percentages adding up to 100. */
    public int[] percentages() {
        return Percentages.of(wins, draws, losses);
    }
}
