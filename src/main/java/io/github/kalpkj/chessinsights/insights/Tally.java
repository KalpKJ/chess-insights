package io.github.kalpkj.chessinsights.insights;

/**
 * A count of games won, drawn and lost, from the player's side: the shape of
 * every row of results (by colour, by opening, by move). Each row only says
 * its counts; the score and the percentages are worked out here, once.
 */
public interface Tally {

    int games();

    int wins();

    int draws();

    int losses();

    /** The chess score as a percentage: a win counts 1, a draw ½. */
    default double score() {
        return (wins() + draws() / 2.0) * 100 / games();
    }

    /** Wins, draws and losses as whole percentages adding up to 100. */
    default int[] percentages() {
        return Percentages.of(wins(), draws(), losses());
    }
}
