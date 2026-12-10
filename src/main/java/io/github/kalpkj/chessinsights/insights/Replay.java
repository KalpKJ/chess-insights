package io.github.kalpkj.chessinsights.insights;

import java.time.Instant;
import java.util.List;

/**
 * One of the player's games, with every move and the position after it, to
 * step through on a board (#26). Positions are counted in plies: 0 is the
 * start, 1 after White's first move, and so on to {@link #lastPly()}.
 *
 * @param result as in the games table: "1-0", "0-1" or "1/2-1/2"
 * @param color  the player's colour in this game
 */
public record Replay(long id, String url, Instant endedAt, String timeClass, String result, String endedBy,
        String white, int whiteRating, String black, int blackRating, String color, List<ReplayMove> moves) {

    public int lastPly() {
        return moves.size();
    }

    /** A ply inside the game: below 0 is the start, past the end is the end. */
    public int clamp(int ply) {
        return Math.max(0, Math.min(ply, lastPly()));
    }

    /** The position at a ply. */
    public String fenAt(int ply) {
        return ply == 0 ? Line.START : moves.get(ply - 1).fen();
    }

    /** The move that led to the position at a ply, or null at the start. */
    public ReplayMove lastMoveAt(int ply) {
        return ply == 0 ? null : moves.get(ply - 1);
    }

    /** For screen readers: "After 1. e4. Black to move." */
    public String describe(int ply) {
        String toMove = fenAt(ply).split(" ")[1].equals("w") ? "White to move." : "Black to move.";
        return ply == 0 ? "The starting position. " + toMove : "After " + lastMoveAt(ply).named() + ". " + toMove;
    }

    /** "win", "draw" or "loss", for the player. */
    public String outcome() {
        if (result.equals("1/2-1/2")) {
            return "draw";
        }
        boolean whiteWon = result.equals("1-0");
        return whiteWon == color.equals("white") ? "win" : "loss";
    }

    /** Only links to Chess.com are shown as links (the same allow list as the import page). */
    public boolean linkable() {
        return url.startsWith("https://www.chess.com/");
    }
}
