package io.github.kalpkj.chessinsights.insights;

/**
 * A player's results with one colour in one time control.
 *
 * @param color     "white" or "black"
 * @param timeClass "bullet", "blitz", "rapid" or "daily"
 */
public record ResultRow(String color, String timeClass, int games, int wins, int draws, int losses) implements Tally {
}
