package io.github.kalpkj.chessinsights.drills;

/**
 * The move a player usually makes in a card's position, and how their games
 * went after it.
 *
 * @param games  in how many of their games they played it there
 * @param points what those games scored (a win 1, a draw ½)
 */
public record UsualResult(String san, String uci, int games, double points) {

    /** As a percentage. */
    public double score() {
        return points * 100 / games;
    }
}
