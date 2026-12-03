package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/**
 * The newest of a set of games.
 *
 * @param total how many games there are in all
 * @param games the newest ones, newest first
 */
public record GamesList(int total, List<GameSummary> games) {
}
