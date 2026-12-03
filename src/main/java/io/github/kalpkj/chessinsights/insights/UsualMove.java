package io.github.kalpkj.chessinsights.insights;

/**
 * The move a player played most often from a position.
 *
 * @param games in how many of their games they played it there
 */
public record UsualMove(String san, String uci, int games) {
}
