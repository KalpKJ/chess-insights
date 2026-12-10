package io.github.kalpkj.chessinsights.insights;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Where every square and piece of one position goes on an SVG board (#26),
 * worked out in Java like {@link RatingChart}, so it's unit tested and the
 * template only draws it. 8 × 45 = 360 units a side.
 *
 * Pieces are Unicode chess symbols. Both sides use the solid ones (♚♛♜♝♞♟),
 * filled white or black, which reads better than the outline set.
 */
public final class BoardView {

    public static final int SQUARE = 45;
    public static final int SIZE = 8 * SQUARE;

    private static final Map<Character, String> GLYPHS = Map.of(
            'k', "♚", 'q', "♛", 'r', "♜", 'b', "♝", 'n', "♞", 'p', "♟");

    private final List<Square> squares;
    private final List<String> files;
    private final List<String> ranks;

    private BoardView(List<Square> squares, List<String> files, List<String> ranks) {
        this.squares = squares;
        this.files = files;
        this.ranks = ranks;
    }

    /**
     * @param fen          the position, in the chess_fen format
     * @param whiteAtBottom true to see it from White's side
     * @param lastMove     the move just played, in UCI ("e2e4"), to mark its two squares; or null
     */
    public static BoardView of(String fen, boolean whiteAtBottom, String lastMove) {
        // FEN's first field lists the ranks from 8 down to 1; a digit is that many empty squares.
        char[][] board = new char[8][8];  // [rank 0..7 = 1..8][file 0..7 = a..h]
        String[] rows = fen.split(" ")[0].split("/");
        for (int r = 0; r < 8; r++) {
            int file = 0;
            for (char c : rows[r].toCharArray()) {
                if (Character.isDigit(c)) {
                    file += c - '0';
                } else {
                    board[7 - r][file++] = c;
                }
            }
        }
        String from = lastMove == null ? null : lastMove.substring(0, 2);
        String to = lastMove == null ? null : lastMove.substring(2, 4);

        List<Square> squares = new ArrayList<>();
        List<String> files = new ArrayList<>();
        List<String> ranks = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            int rank = whiteAtBottom ? 7 - row : row;
            ranks.add(String.valueOf(rank + 1));
            for (int column = 0; column < 8; column++) {
                int file = whiteAtBottom ? column : 7 - column;
                if (row == 0) {
                    files.add(String.valueOf((char) ('a' + file)));
                }
                String name = "" + (char) ('a' + file) + (rank + 1);
                char piece = board[rank][file];
                squares.add(new Square(name, column * SQUARE, row * SQUARE, (file + rank) % 2 == 1,
                        piece == 0 ? null : GLYPHS.get(Character.toLowerCase(piece)),
                        piece != 0 && Character.isUpperCase(piece),
                        name.equals(from) || name.equals(to)));
            }
        }
        return new BoardView(squares, files, ranks);
    }

    /** All 64 squares, row by row from the top left, as they're drawn. */
    public List<Square> squares() {
        return squares;
    }

    /** One square by name, e.g. "e4". */
    public Square square(String name) {
        return squares.stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow();
    }

    /** The file letters from left to right, as the board faces. */
    public List<String> files() {
        return files;
    }

    /** The rank numbers from top to bottom, as the board faces. */
    public List<String> ranks() {
        return ranks;
    }

    public int size() {
        return SIZE;
    }

    public int squareSize() {
        return SQUARE;
    }

    /**
     * One square, placed.
     *
     * @param piece      the piece's symbol, or null if the square is empty
     * @param whitePiece true for a White piece
     * @param lastMove   true if the last move left from or arrived on it
     */
    public record Square(String name, int x, int y, boolean light, String piece, boolean whitePiece,
            boolean lastMove) {

        /** The centre, where the piece is drawn. */
        public double cx() {
            return x + SQUARE / 2.0;
        }

        public double cy() {
            return y + SQUARE / 2.0;
        }
    }
}
