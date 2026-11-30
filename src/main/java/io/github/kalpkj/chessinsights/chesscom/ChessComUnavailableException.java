package io.github.kalpkj.chessinsights.chesscom;

/** Chess.com couldn't be reached, answered with an error, or kept asking us to slow down. */
public class ChessComUnavailableException extends RuntimeException {

    public ChessComUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
