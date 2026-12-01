package io.github.kalpkj.chessinsights.importing;

import java.util.List;

import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * Real move lists for tests, made by the real PGN reader (itself tested in
 * ChesslibPgnReaderTest), so tests elsewhere don't have to write FEN by hand.
 */
public final class TestMoves {

    private static final PgnReader READER = new ChesslibPgnReader();

    private TestMoves() {
    }

    /** e.g. TestMoves.of("1. e4 e5 2. Nf3") */
    public static List<PlayedMove> of(String moves) {
        return READER.movesOf(moves + " *");
    }
}
