package io.github.kalpkj.chessinsights.engine;

/** The engine program couldn't be started, or stopped answering. */
public class EngineException extends RuntimeException {

    public EngineException(String message) {
        super(message);
    }

    public EngineException(String message, Throwable cause) {
        super(message, cause);
    }
}
