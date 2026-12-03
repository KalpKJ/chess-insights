package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/**
 * The most costly of a player's leaks.
 *
 * @param total how many leaks there are in all
 * @param shown the most costly ones, most costly first
 */
public record Leaks(int total, List<Leak> shown) {
}
