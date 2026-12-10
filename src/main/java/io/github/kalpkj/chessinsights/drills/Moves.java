package io.github.kalpkj.chessinsights.drills;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;

/** The rules of chess, from chesslib: is a move allowed? */
final class Moves {

    private Moves() {
    }

    /** True if {@code uci} ("g1f3", "e7e8q") is a legal move in the position. */
    static boolean isLegal(String fen, String uci) {
        if (uci == null || !uci.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
            return false;
        }
        return board(fen).legalMoves().stream().map(Move::toString).anyMatch(uci::equals);
    }

    /**
     * Where each piece of the side to move can go: "g1" to ["f3", "h3"]. A
     * promotion counts once (the board makes it a queen). Sorted, so pages
     * and tests see the same order.
     */
    static Map<String, List<String>> legalTargets(String fen) {
        Map<String, TreeSet<String>> targets = new TreeMap<>();
        for (Move move : board(fen).legalMoves()) {
            String uci = move.toString();
            targets.computeIfAbsent(uci.substring(0, 2), from -> new TreeSet<>()).add(uci.substring(2, 4));
        }
        return targets.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> List.copyOf(entry.getValue()), (a, b) -> a, TreeMap::new));
    }

    /** The position after a legal move, as a FEN. */
    static String after(String fen, String uci) {
        Board board = board(fen);
        board.doMove(new Move(uci, board.getSideToMove()));
        return board.getFen();
    }

    private static Board board(String fen) {
        Board board = new Board();
        // chesslib wants all six FEN fields; ours has four (lesson 5).
        board.loadFromFen(fen.trim().split("\\s+").length == 4 ? fen + " 0 1" : fen);
        return board;
    }
}
