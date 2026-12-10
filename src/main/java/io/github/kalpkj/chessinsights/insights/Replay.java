package io.github.kalpkj.chessinsights.insights;

import java.time.Instant;
import java.util.ArrayList;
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

    // --- the review (#29 follow-up) ---

    /** How many moves Stockfish has judged so far. */
    public int reviewedMoves() {
        return (int) moves.stream().filter(m -> m.quality() != null).count();
    }

    /** True once every move is judged. */
    public boolean reviewed() {
        return reviewedMoves() == moves.size();
    }

    /**
     * One side's slips in words: "2 inaccuracies, 1 blunder", or "no
     * inaccuracies, mistakes or blunders"; null until the game is reviewed.
     */
    public String flawsOf(boolean white) {
        if (!reviewed() || moves.isEmpty()) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        for (MoveQuality quality : List.of(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) {
            long count = moves.stream().filter(m -> m.white() == white && m.quality() == quality).count();
            if (count > 0) {
                String word = quality == MoveQuality.INACCURACY && count > 1 ? "inaccuracies"
                        : quality.word() + (count > 1 ? "s" : "");
                parts.add(count + " " + word);
            }
        }
        return parts.isEmpty() ? "no inaccuracies, mistakes or blunders" : String.join(", ", parts);
    }

    /** The moves in pairs, one row per move number, as in a scoresheet. */
    public List<MoveRow> rows() {
        List<MoveRow> rows = new ArrayList<>();
        for (int i = 0; i < moves.size(); i += 2) {
            rows.add(new MoveRow(moves.get(i).number(), moves.get(i), i + 1 < moves.size() ? moves.get(i + 1) : null));
        }
        return rows;
    }

    /** Every position, for the scripted board to step through without reloading. */
    public List<Step> steps() {
        List<Step> steps = new ArrayList<>();
        for (int ply = 0; ply <= lastPly(); ply++) {
            ReplayMove last = lastMoveAt(ply);
            MoveQuality quality = last == null ? null : last.quality();
            steps.add(new Step(ply, fenAt(ply).split(" ")[0],
                    last == null ? null : last.uci().substring(0, 2),
                    last == null ? null : last.uci().substring(2, 4),
                    describe(ply), last == null ? null : last.note(),
                    quality == null ? null : quality.word(), quality == null ? null : quality.sign()));
        }
        return steps;
    }

    /** A move number's White and Black move; {@code black} is null after White's last move. */
    public record MoveRow(int number, ReplayMove white, ReplayMove black) {
    }

    /**
     * One position for the scripted board.
     *
     * @param placement the first field of its FEN, all gchessboard needs
     * @param from      where the last move started, or null at the start
     * @param note      what Stockfish made of the last move, or null
     * @param quality   its label ("blunder"), or null until reviewed
     * @param sign      the label's sign ("??"), drawn on the board; empty for a good move
     */
    public record Step(int ply, String placement, String from, String to, String description, String note,
            String quality, String sign) {
    }
}
