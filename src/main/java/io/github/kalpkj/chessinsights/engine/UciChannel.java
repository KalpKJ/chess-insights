package io.github.kalpkj.chessinsights.engine;

/**
 * The two pipes to an engine program: lines go in, lines come out. Behind an
 * interface so UciEngine's tests can script the program's side.
 */
interface UciChannel extends AutoCloseable {

    void send(String line);

    /** The next line the program writes, waiting for it; null once it has quit. */
    String readLine();

    @Override
    void close();
}
