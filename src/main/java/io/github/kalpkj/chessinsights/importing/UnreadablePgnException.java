package io.github.kalpkj.chessinsights.importing;

/** A game's PGN can't be read as a legal game of standard chess. */
public class UnreadablePgnException extends RuntimeException {

    public UnreadablePgnException(String message) {
        super(message);
    }

    public UnreadablePgnException(String message, Throwable cause) {
        super(message, cause);
    }
}
