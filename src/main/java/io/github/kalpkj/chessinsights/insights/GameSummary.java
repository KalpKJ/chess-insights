package io.github.kalpkj.chessinsights.insights;

import java.time.Instant;

/**
 * One of a player's games, from their side.
 *
 * @param id      the game's own id, for its replay page (#26)
 * @param ply     where in the game it reached the position listed, so its replay opens there
 * @param url     the game on Chess.com
 * @param outcome "win", "draw" or "loss", for the player
 */
public record GameSummary(long id, int ply, String url, Instant endedAt, String timeClass, String opponent, int opponentRating,
        String outcome) {

    /** Only links to Chess.com are shown as links (the same allow list as the import page). */
    public boolean linkable() {
        return url.startsWith("https://www.chess.com/");
    }
}
