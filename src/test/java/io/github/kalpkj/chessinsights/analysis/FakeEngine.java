package io.github.kalpkj.chessinsights.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.kalpkj.chessinsights.engine.Engine;
import io.github.kalpkj.chessinsights.engine.EngineException;
import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.engine.Evaluation;

/** An engine that answers from a table, and remembers what it was asked. */
class FakeEngine implements Engine {

    private final Map<String, List<EngineMove>> best = new HashMap<>();
    final List<String> asked = new ArrayList<>();
    String failOn;

    FakeEngine knows(String fen, EngineMove... moves) {
        best.put(fen, List.of(moves));
        return this;
    }

    @Override
    public String name() {
        return "Fakefish 1";
    }

    @Override
    public List<EngineMove> topMoves(String fen, int count, int depth) {
        asked.add("top " + count + " at depth " + depth + ": " + fen);
        if (fen.equals(failOn)) {
            throw new EngineException("The engine stopped answering");
        }
        return best.getOrDefault(fen, List.of()).stream().limit(count).toList();
    }

    @Override
    public Evaluation evaluate(String fen, String uci, int depth) {
        asked.add("evaluate " + uci + " at depth " + depth + ": " + fen);
        return Evaluation.centipawns(-50);
    }
}
