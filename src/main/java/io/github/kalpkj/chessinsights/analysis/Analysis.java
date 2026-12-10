package io.github.kalpkj.chessinsights.analysis;

import java.time.Instant;
import java.util.List;

/** What an engine said about one position: its best moves, then any evaluated on their own. */
public record Analysis(long positionId, String engine, int depth, Instant analysedAt, List<AnalysedMove> moves) {

    public Analysis {
        moves = List.copyOf(moves);
    }
}
