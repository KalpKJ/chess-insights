package io.github.kalpkj.chessinsights.insights;

/**
 * A count of games won, drawn and lost, from the player's side: the shape of
 * every row of results (by colour, by opening, by move). Each row only says
 * its counts; the score and the percentages are worked out here, once.
 */
public interface Tally {

    /**
     * Below this many games a score says more about luck than about the
     * player: it's marked "few games" wherever it's shown (#65). Written once,
     * here, for every score on every page.
     */
    int FEW_GAMES = 20;

    int games();

    int wins();

    int draws();

    int losses();

    /** The chess score as a percentage: a win counts 1, a draw ½. */
    default double score() {
        return (wins() + draws() / 2.0) * 100 / games();
    }

    /** True if the score comes from fewer than {@link #FEW_GAMES} games. */
    default boolean fewGames() {
        return games() < FEW_GAMES;
    }

    /** Wins, draws and losses as whole percentages adding up to 100. */
    default int[] percentages() {
        return Percentages.of(wins(), draws(), losses());
    }
}
