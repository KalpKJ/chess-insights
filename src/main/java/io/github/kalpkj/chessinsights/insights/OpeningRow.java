package io.github.kalpkj.chessinsights.insights;

/**
 * A player's results with one colour in one opening.
 *
 * @param opening the name of the deepest named position the games reached,
 *                e.g. "Ruy Lopez"
 * @param color   "white" or "black"
 */
public record OpeningRow(String opening, String color, int games, int wins, int draws, int losses) implements Tally {
}
