package io.github.kalpkj.chessinsights.insights;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A line of moves from the starting position, and the position it reaches.
 *
 * @param positionId the reached position's id in the database
 * @param fen        the reached position, in the chess_fen format
 * @param opening    the reached position's opening name, or null if it has none
 * @param steps      the moves, first to last; empty at the starting position
 */
public record Line(long positionId, String fen, String opening, List<TreeStep> steps) {

    /** The starting position, in the chess_fen format. */
    public static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -";

    /** FEN's second field says whose turn it is: "w" or "b". */
    public boolean whiteToMove() {
        return fen.split(" ")[1].equals("w");
    }

    /** The address's moves for the position after {@code step}: "e2e4,e7e5". */
    public String movesThrough(TreeStep step) {
        return join(steps.stream().limit(step.ply()).map(TreeStep::uci));
    }

    /** The address's moves for the position after this line and one more move. */
    public String movesThen(String uci) {
        return join(Stream.concat(steps.stream().map(TreeStep::uci), Stream.of(uci)));
    }

    /** The moves as written down: "1. e4 e5 2. Nf3". */
    public String text() {
        return steps.stream().map(TreeStep::label).collect(Collectors.joining(" "));
    }

    /** The address's moves for this position. */
    public String moves() {
        return join(steps.stream().map(TreeStep::uci));
    }

    private static String join(Stream<String> moves) {
        return moves.collect(Collectors.joining(","));
    }
}
