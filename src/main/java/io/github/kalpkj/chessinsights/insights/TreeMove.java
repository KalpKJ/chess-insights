package io.github.kalpkj.chessinsights.insights;

/**
 * One move played from a position, with the results of the player's games
 * that played it, counted from the player's side whoever made the move.
 */
public record TreeMove(String san, String uci, int games, int wins, int draws, int losses) implements Tally {
}
