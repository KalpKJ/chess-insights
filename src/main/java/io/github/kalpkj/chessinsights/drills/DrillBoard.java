package io.github.kalpkj.chessinsights.drills;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import io.github.kalpkj.chessinsights.insights.BoardView;

/**
 * A card's board, as 64 buttons (#29). Answering takes two clicks, the piece
 * and then its square, with no JavaScript: each button submits one value,
 * {@code move}, and the page is drawn again from it.
 * <ul>
 * <li>No piece chosen: the player's own pieces submit their square ("g1").
 * <li>A piece chosen: every square submits the move there ("g1f3"); another
 *     of the player's pieces submits its square instead, to choose it; the
 *     chosen piece submits nothing (""), to put it back.
 * </ul>
 * Where each square goes comes from {@link BoardView}, so it faces the
 * player as the replay's board does.
 */
public final class DrillBoard {

    private final List<Cell> cells;
    private final String selected;
    private final String fen;
    private final Map<String, List<String>> legal;

    private DrillBoard(List<Cell> cells, String selected, String fen, Map<String, List<String>> legal) {
        this.cells = cells;
        this.selected = selected;
        this.fen = fen;
        this.legal = legal;
    }

    /**
     * The board while answering.
     *
     * @param color  the player's colour, who is to move
     * @param chosen the square of the piece chosen so far, or null; ignored
     *               unless it holds one of the player's pieces
     */
    public static DrillBoard choosing(String fen, String color, String chosen) {
        BoardView view = BoardView.of(fen, color.equals("white"), null);
        boolean white = color.equals("white");
        BoardView.Square from = view.squares().stream()
                .filter(s -> s.name().equals(chosen) && s.piece() != null && s.whitePiece() == white)
                .findFirst().orElse(null);
        List<Cell> cells = new ArrayList<>();
        for (BoardView.Square square : view.squares()) {
            boolean mine = square.piece() != null && square.whitePiece() == white;
            String action;
            if (from == null) {
                action = mine ? square.name() : null;
            } else if (square == from) {
                action = "";
            } else if (mine) {
                action = square.name();
            } else {
                action = from.name() + square.name() + promotion(from, square, white);
            }
            cells.add(cell(square, action, square == from, false));
        }
        String described = from == null ? null
                : from.pieceName().substring(6) + " on " + from.name();  // "white knight" less "white "
        return new DrillBoard(cells, described, fen, Moves.legalTargets(fen));
    }

    /** The board once answered: after the move (a legal one), no buttons, and the move marked. */
    public static DrillBoard answered(String fen, String color, String uci) {
        String after = Moves.after(fen, uci);
        BoardView view = BoardView.of(after, color.equals("white"), uci);
        List<Cell> cells = new ArrayList<>();
        for (BoardView.Square square : view.squares()) {
            cells.add(cell(square, null, false, square.lastMove()));
        }
        return new DrillBoard(cells, null, after, Map.of());
    }

    // A pawn reaching the last rank becomes a queen: almost always the move
    // meant, and one click fewer than asking.
    private static String promotion(BoardView.Square from, BoardView.Square to, boolean white) {
        boolean pawn = from.piece().charAt(1) == 'P';
        char lastRank = white ? '8' : '1';
        return pawn && to.name().charAt(1) == lastRank ? "q" : "";
    }

    private static Cell cell(BoardView.Square square, String action, boolean selected, boolean marked) {
        String contents = square.piece() == null ? "empty" : square.pieceName();
        return new Cell(square.name(), square.light(), square.piece(), square.name() + ", " + contents, action,
                selected, marked, square.rankLabel(), square.fileLabel());
    }

    /** All 64, row by row from the top left. */
    public List<Cell> cells() {
        return cells;
    }

    public Cell cell(String name) {
        return cells.stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    /** The squares the answered move left and reached, "g8 f6", for the scripted board; else "". */
    public String marked() {
        return cells.stream().filter(Cell::marked).map(Cell::name).collect(Collectors.joining(" "));
    }

    /** The position shown, for the scripted board (drill.js). */
    public String fen() {
        return fen;
    }

    /**
     * Where each piece can go, as JSON for the scripted board: {"g1":["f3","h3"]}.
     * Empty once answered. Square names need no escaping.
     */
    public String legalJson() {
        return legal.entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + e.getValue().stream()
                        .map(to -> "\"" + to + "\"").collect(Collectors.joining(",", "[", "]")))
                .collect(Collectors.joining(",", "{", "}"));
    }

    /** The chosen piece in words, "knight on g1", or null if none is chosen. */
    public String selected() {
        return selected;
    }

    /**
     * One square.
     *
     * @param piece  its piece's image name ("wN"), or null
     * @param label  what a screen reader says: "g1, white knight" or "e4, empty"
     * @param action the value its button submits, or null if it isn't a button you can press
     * @param marked true if the move answered left from or arrived on it
     */
    public record Cell(String name, boolean light, String piece, String label, String action, boolean selected,
            boolean marked, String rankLabel, String fileLabel) {
    }
}
