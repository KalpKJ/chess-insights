package io.github.kalpkj.chessinsights.players;

import java.time.Instant;

/**
 * A player whose games were imported, with a summary of those games.
 *
 * @param username        as Chess.com spells it, e.g. "Alice_Test"
 * @param games           the player's stored games
 * @param latestEndedAt   when their most recent stored game ended
 * @param firstImportedAt when they were first imported
 * @param lastImportedAt  when they were last imported
 */
public record ImportedPlayer(String username, long games, Instant latestEndedAt,
        Instant firstImportedAt, Instant lastImportedAt) {
}
