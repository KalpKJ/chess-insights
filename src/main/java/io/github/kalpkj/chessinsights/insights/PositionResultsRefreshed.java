package io.github.kalpkj.chessinsights.insights;

/**
 * Announced once position_results has been worked out again after an import,
 * so the leaks are up to date. Anything that works on the leaks listens.
 */
public record PositionResultsRefreshed() {
}
