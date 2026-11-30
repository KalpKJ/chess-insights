package io.github.kalpkj.chessinsights.chesscom;

import java.time.YearMonth;
import java.util.List;

/**
 * Reads a player's games from Chess.com's public API.
 *
 * The rest of the app only ever sees this interface, never HTTP. Tests of the
 * import hand it a stub instead, so they never call the real website.
 */
public interface ChessComClient {

    /**
     * The months in which the player has games, oldest first.
     *
     * @throws ChessComPlayerNotFoundException if there's no such player
     * @throws ChessComUnavailableException if Chess.com can't be reached or keeps refusing
     */
    List<YearMonth> archiveMonths(String username);

    /**
     * Every game the player finished in that month, as Chess.com lists them.
     *
     * @throws ChessComPlayerNotFoundException if there's no such player
     * @throws ChessComUnavailableException if Chess.com can't be reached or keeps refusing
     */
    List<ChessComGame> games(String username, YearMonth month);
}
