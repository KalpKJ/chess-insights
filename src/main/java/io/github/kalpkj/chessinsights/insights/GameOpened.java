package io.github.kalpkj.chessinsights.insights;

/** Announced when a game's replay is opened, so its review can start (#29 follow-up). */
public record GameOpened(long gameId) {
}
