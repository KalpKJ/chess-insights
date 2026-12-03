package io.github.kalpkj.chessinsights.insights;

/**
 * A player's results with one colour in one opening.
 *
 * @param opening the name of the deepest named position the games reached,
 *                e.g. "Ruy Lopez"
 * @param color   "white" or "black"
 */
public record OpeningRow(String opening, String color, int games, int wins, int draws, int losses) {

    /** The chess score as a percentage: a win counts 1, a draw ½. */
    public double score() {
        return Score.of(wins, draws, games);
    }

    /** Wins, draws and losses as whole percentages adding up to 100. */
    public int[] percentages() {
        return Percentages.of(wins, draws, losses);
    }
}
