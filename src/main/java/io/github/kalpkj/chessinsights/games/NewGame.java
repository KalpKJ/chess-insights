package io.github.kalpkj.chessinsights.games;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A game ready to be stored, already in the database's own terms: the result
 * as "1-0"/"0-1"/"1/2-1/2", the ending in our words ("resignation"), and the
 * moves read from the PGN.
 *
 * Turning Chess.com's codes into these terms is the import service's job, not
 * the repository's.
 */
public record NewGame(
        UUID chessComUuid,
        String url,
        NewPlayer white,
        NewPlayer black,
        int whiteRating,
        int blackRating,
        String result,
        String endedBy,
        String timeClass,
        String timeControl,
        boolean rated,
        Instant endedAt,
        String pgn,
        List<PlayedMove> moves) {
}
