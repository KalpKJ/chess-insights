package io.github.kalpkj.chessinsights.chesscom;

/** Chess.com has no player with this username. */
public class ChessComPlayerNotFoundException extends RuntimeException {

    public ChessComPlayerNotFoundException(String username) {
        super("Chess.com has no player called \"" + username + "\"");
    }
}
