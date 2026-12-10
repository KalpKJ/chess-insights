package io.github.kalpkj.chessinsights.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A stand-in for the engine program: it remembers every line sent to it and,
 * when a line starts with a word it was told about, queues that word's reply
 * for readLine. Nothing else answers, so a test only scripts what it needs.
 */
class ScriptedUciChannel implements UciChannel {

    private final Map<String, List<String>> replies = new LinkedHashMap<>();
    private final Deque<String> output = new ArrayDeque<>();
    final List<String> sent = new ArrayList<>();
    boolean closed;

    ScriptedUciChannel() {
        on("uci", "id name Stockfish 19", "id author the Stockfish developers", "uciok");
        on("isready", "readyok");
    }

    /** When a sent line starts with {@code command}, answer with these lines. */
    ScriptedUciChannel on(String command, String... lines) {
        replies.put(command, List.of(lines));
        return this;
    }

    @Override
    public void send(String line) {
        sent.add(line);
        String command = line.split(" ", 2)[0];
        output.addAll(replies.getOrDefault(command, List.of()));
    }

    @Override
    public String readLine() {
        return output.poll(); // null once there's nothing left: the program has gone quiet or quit
    }

    @Override
    public void close() {
        closed = true;
    }
}
