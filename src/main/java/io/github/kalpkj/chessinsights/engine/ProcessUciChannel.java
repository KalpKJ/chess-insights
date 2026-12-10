package io.github.kalpkj.chessinsights.engine;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** A real engine program, started as a separate process. */
final class ProcessUciChannel implements UciChannel {

    private final Process process;
    private final BufferedWriter in;
    private final BufferedReader out;

    private ProcessUciChannel(Process process) {
        this.process = process;
        this.in = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.US_ASCII));
        this.out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.US_ASCII));
    }

    static ProcessUciChannel start(String path) {
        try {
            // Its error messages come out with everything else, so none are lost.
            return new ProcessUciChannel(new ProcessBuilder(path).redirectErrorStream(true).start());
        } catch (IOException e) {
            throw new EngineException("Couldn't start the engine at " + path, e);
        }
    }

    @Override
    public void send(String line) {
        try {
            in.write(line);
            in.write('\n');
            in.flush(); // without this the line could sit in Java's buffer, and the engine would wait forever
        } catch (IOException e) {
            throw new EngineException("Couldn't send \"" + line + "\" to the engine", e);
        }
    }

    @Override
    public String readLine() {
        try {
            return out.readLine();
        } catch (IOException e) {
            throw new EngineException("Couldn't read from the engine", e);
        }
    }

    @Override
    public void close() {
        try {
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroy();
            }
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
        }
    }
}
