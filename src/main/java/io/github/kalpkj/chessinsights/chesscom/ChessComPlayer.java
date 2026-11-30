package io.github.kalpkj.chessinsights.chesscom;

import java.util.UUID;

/**
 * One side of a Chess.com game.
 *
 * @param rating the player's rating in this game
 * @param result Chess.com's code for how the game ended for this player, e.g.
 *               "win", "resigned", "timeout", "agreed", "aborted"
 */
public record ChessComPlayer(UUID uuid, String username, int rating, String result) {
}
