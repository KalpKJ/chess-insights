package io.github.kalpkj.chessinsights.importing;

import java.util.List;

import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * Reads a game written as PGN into its moves, each with the positions before
 * and after it, in the formats the database stores.
 *
 * An interface so the import service depends on "something that reads PGN",
 * not on a particular chess library.
 */
public interface PgnReader {

    /**
     * The game's moves in order, ply 1 first. Empty if the game has no moves.
     *
     * @throws UnreadablePgnException if the text isn't a legal game of standard
     *         chess from the usual starting position
     */
    List<PlayedMove> movesOf(String pgn);
}
