package io.github.kalpkj.chessinsights.games;

import java.time.Instant;

/**
 * How many games are stored, and when the most recent one ended.
 *
 * @param games         the number of stored games
 * @param latestEndedAt when the most recent game ended, or null when there are no games
 */
public record GameTotals(long games, Instant latestEndedAt) {
}
