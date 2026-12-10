package io.github.kalpkj.chessinsights.analysis;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;

/** Engines speak UCI ("g1f3"); pages show SAN ("Nf3"). chesslib knows both. */
public final class Notation {

    private Notation() {
    }

    public static String san(String fen, String uci) {
        // chesslib wants all six FEN fields; ours has four (lesson 5).
        String full = fen.trim().split("\\s+").length == 4 ? fen + " 0 1" : fen;
        Side toMove = full.split(" ")[1].equals("w") ? Side.WHITE : Side.BLACK;
        MoveList moves = new MoveList(full);
        moves.add(new Move(uci, toMove));
        return moves.toSanArray()[0];
    }
}
