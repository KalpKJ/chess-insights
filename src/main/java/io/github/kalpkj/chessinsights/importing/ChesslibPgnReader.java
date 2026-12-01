package io.github.kalpkj.chessinsights.importing;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;

import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * Reads PGN with chesslib, which knows the rules of chess.
 *
 * Two steps: strip the PGN down to just the moves (no headers, comments,
 * move numbers or result), then replay them on a board one by one, writing
 * down each position.
 */
@Component
class ChesslibPgnReader implements PgnReader {

    // [Name "value"] header lines.
    private static final Pattern HEADER = Pattern.compile("^\\s*\\[(\\w+)\\s+\"(.*)\"\\]\\s*$", Pattern.MULTILINE);
    // {a comment}, such as Chess.com's clock times, or ; a comment to the end of the line.
    private static final Pattern COMMENT = Pattern.compile("\\{[^}]*\\}|;[^\\n]*");
    // A variation: (moves in brackets) with no brackets inside; removed innermost first.
    private static final Pattern VARIATION = Pattern.compile("\\([^()]*\\)");
    // $1, $2 ...: symbols such as "good move" in numeric form.
    private static final Pattern NAG = Pattern.compile("\\$[0-9]+");
    // The result at the very end: 1-0, 0-1, 1/2-1/2 or * (unfinished).
    private static final Pattern RESULT = Pattern.compile("(1-0|0-1|1/2-1/2|\\*)\\s*$");
    // Move numbers: "1." before White's move, "1..." before Black's.
    private static final Pattern MOVE_NUMBER = Pattern.compile("[0-9]+\\.(\\.\\.)?");

    @Override
    public List<PlayedMove> movesOf(String pgn) {
        if (pgn == null || pgn.isBlank()) {
            throw new UnreadablePgnException("The game is empty");
        }
        refuseCustomStartingPosition(pgn);

        String movetext = movetextOf(pgn);
        if (movetext.isEmpty()) {
            return List.of();
        }

        MoveList moves = new MoveList();
        String[] san;
        try {
            moves.loadFromSan(movetext);
            san = moves.toSanArray();
        } catch (RuntimeException e) {
            // Usually chesslib's MoveConversionException (an unknown or illegal
            // move), but any failure to read the moves means the same thing.
            throw new UnreadablePgnException("Couldn't read the moves \"" + shorten(movetext) + "\": " + e.getMessage(), e);
        }

        Board board = new Board();
        List<PlayedMove> played = new ArrayList<>(moves.size());
        for (int i = 0; i < moves.size(); i++) {
            Move move = moves.get(i);
            String before = fen(board);
            if (!board.doMove(move, true)) {
                throw new UnreadablePgnException("Move " + (i + 1) + " (" + san[i] + ") is illegal");
            }
            played.add(new PlayedMove(i + 1, before, move.toString(), san[i], fen(board)));
        }
        return List.copyOf(played);
    }

    /** FEN as the database stores it: no move counters, en passant only if a capture is possible. */
    private static String fen(Board board) {
        return board.getFen(false, true);
    }

    private static void refuseCustomStartingPosition(String pgn) {
        Matcher header = HEADER.matcher(pgn);
        while (header.find()) {
            String name = header.group(1);
            if (name.equalsIgnoreCase("FEN") || (name.equalsIgnoreCase("SetUp") && header.group(2).equals("1"))) {
                throw new UnreadablePgnException("The game starts from a custom starting position, not the usual one");
            }
        }
    }

    /** Just the moves, separated by single spaces: "e4 e5 Nf3 Nc6". */
    static String movetextOf(String pgn) {
        String text = HEADER.matcher(pgn).replaceAll("");
        text = COMMENT.matcher(text).replaceAll(" ");
        String previous;
        do {
            previous = text;
            text = VARIATION.matcher(text).replaceAll(" ");
        } while (!text.equals(previous));
        text = NAG.matcher(text).replaceAll(" ");
        text = RESULT.matcher(text.strip()).replaceAll("");
        text = MOVE_NUMBER.matcher(text).replaceAll(" ");
        return text.strip().replaceAll("\\s+", " ");
    }

    private static String shorten(String text) {
        return text.length() <= 60 ? text : text.substring(0, 57) + "...";
    }
}
