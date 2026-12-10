package io.github.kalpkj.chessinsights.engine;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Talks to an engine in UCI, the plain-text protocol that Stockfish and most
 * engines speak: commands go in a line at a time, and the engine answers with
 * lines of its own. One program does one search at a time, so every
 * conversation with it is {@code synchronized}.
 */
public final class UciEngine implements Engine, AutoCloseable {

    private static final Pattern UCI_MOVE = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");

    private final UciChannel channel;
    private final String name;

    UciEngine(UciChannel channel) {
        this.channel = channel;
        // "uci" asks the program to switch to UCI and introduce itself.
        channel.send("uci");
        String found = "an unnamed engine";
        for (String line = next(); !line.equals("uciok"); line = next()) {
            if (line.startsWith("id name ")) {
                found = line.substring("id name ".length());
            }
        }
        this.name = found;
    }

    /** Starts the program at {@code path} and introduces itself to it. */
    public static UciEngine start(String path) {
        return new UciEngine(ProcessUciChannel.start(path));
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public synchronized List<EngineMove> topMoves(String fen, int count, int depth) {
        return search(fen, count, "go depth " + depth);
    }

    @Override
    public synchronized Evaluation evaluate(String fen, String uci, int depth) {
        if (!UCI_MOVE.matcher(uci).matches()) {
            throw new IllegalArgumentException("Not a UCI move: " + uci);
        }
        // searchmoves: look only at this first move, then search as usual after it.
        List<EngineMove> moves = search(fen, 1, "go depth " + depth + " searchmoves " + uci);
        if (moves.isEmpty()) {
            throw new EngineException(uci + " isn't a legal move in " + fen);
        }
        return moves.get(0).evaluation();
    }

    private List<EngineMove> search(String fen, int count, String go) {
        // MultiPV: how many best lines to report at once.
        channel.send("setoption name MultiPV value " + count);
        waitUntilReady();
        channel.send("position fen " + withMoveCounters(fen));
        channel.send(go);

        // The engine reports as it searches deeper; a later line for the same
        // rank replaces an earlier one, so what's left is the deepest result.
        Map<Integer, EngineMove> byRank = new TreeMap<>();
        for (String line = next(); !line.startsWith("bestmove"); line = next()) {
            EngineMove move = parseInfo(line);
            if (move != null) {
                byRank.put(move.rank(), move);
            }
        }
        return List.copyOf(byRank.values());
    }

    // "isready" waits until the engine has finished applying settings.
    private void waitUntilReady() {
        channel.send("isready");
        while (!next().equals("readyok")) {
            // skip anything else it says meanwhile
        }
    }

    /**
     * Reads one "info" line such as
     * {@code info depth 18 multipv 2 score cp 10 nodes 979965 pv b1c3 g8f6},
     * or returns null for a line that doesn't carry an exact score for a move.
     */
    static EngineMove parseInfo(String line) {
        String[] words = line.split(" ");
        if (!words[0].equals("info")) {
            return null;
        }
        int rank = 1; // with MultiPV 1 some engines leave "multipv" out
        Evaluation evaluation = null;
        String move = null;
        for (int i = 1; i < words.length; i++) {
            switch (words[i]) {
                case "string" -> {
                    return null; // free text for humans
                }
                case "lowerbound", "upperbound" -> {
                    return null; // "at least" or "at most": not the move's real score
                }
                case "multipv" -> rank = Integer.parseInt(words[++i]);
                case "score" -> {
                    String kind = words[++i];
                    int value = Integer.parseInt(words[++i]);
                    if (kind.equals("mate") && value == 0) {
                        return null; // already mate or stalemate: no move to score
                    }
                    evaluation = kind.equals("mate") ? Evaluation.mateIn(value) : Evaluation.centipawns(value);
                }
                case "pv" -> {
                    // The rest of the line is the line of play; its first move is the one scored.
                    move = i + 1 < words.length ? words[i + 1] : null;
                    i = words.length;
                }
                default -> {
                    // depth, nodes, nps, time... not needed
                }
            }
        }
        return evaluation == null || move == null ? null : new EngineMove(rank, move, evaluation);
    }

    // The database keeps FEN's first four fields only (lesson 5); UCI wants
    // all six, so add "no captures or pawn moves lately, move 1".
    private static String withMoveCounters(String fen) {
        return fen.trim().split("\\s+").length == 4 ? fen + " 0 1" : fen;
    }

    private String next() {
        String line = channel.readLine();
        if (line == null) {
            throw new EngineException("The engine stopped answering");
        }
        return line;
    }

    @Override
    public synchronized void close() {
        channel.send("quit");
        channel.close();
    }
}
