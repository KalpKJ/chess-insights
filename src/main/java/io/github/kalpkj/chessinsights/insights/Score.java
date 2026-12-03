package io.github.kalpkj.chessinsights.insights;

/** The chess score, written once for every table of results. */
final class Score {

    private Score() {
    }

    /** A win counts 1 and a draw ½, as a percentage of the games. */
    static double of(int wins, int draws, int games) {
        return (wins + draws / 2.0) * 100 / games;
    }
}
