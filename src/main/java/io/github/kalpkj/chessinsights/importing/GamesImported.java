package io.github.kalpkj.chessinsights.importing;

/**
 * Announced when an import has saved new games, for anything that keeps
 * results worked out from the games (the insights' saved summaries) and so
 * must bring them up to date. The import doesn't know who listens.
 *
 * @param username the player whose games were imported, as typed
 * @param added    how many games were new
 */
public record GamesImported(String username, int added) {
}
