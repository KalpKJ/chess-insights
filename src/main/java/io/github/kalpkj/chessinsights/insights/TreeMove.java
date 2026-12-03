package io.github.kalpkj.chessinsights.insights;

/**
 * One move played from a position, with the results of the player's games
 * that played it, counted from the player's side whoever made the move.
 */
public record TreeMove(String san, String uci, int games, int wins, int draws, int losses) {

    /** The chess score as a percentage: a win counts 1, a draw ½. */
    public double score() {
        return Score.of(wins, draws, games);
    }

    /** Wins, draws and losses as whole percentages adding up to 100. */
    public int[] percentages() {
        return Percentages.of(wins, draws, losses);
    }
}
