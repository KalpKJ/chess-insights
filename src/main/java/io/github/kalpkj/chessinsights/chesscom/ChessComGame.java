package io.github.kalpkj.chessinsights.chesscom;

import java.time.Instant;
import java.util.UUID;

/**
 * One game as Chess.com describes it, before the import decides whether and
 * how to store it.
 *
 * @param timeControl e.g. "180+2" (3 minutes plus 2 seconds a move) or "1/86400" (a day a move)
 * @param timeClass   "bullet", "blitz", "rapid" or "daily"
 * @param rules       "chess" for standard chess; anything else is a variant
 */
public record ChessComGame(
        UUID uuid,
        String url,
        String pgn,
        String timeControl,
        String timeClass,
        String rules,
        boolean rated,
        Instant endedAt,
        ChessComPlayer white,
        ChessComPlayer black) {
}
