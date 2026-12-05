package io.github.kalpkj.chessinsights.insights;

import java.util.List;
import java.util.Optional;

/** A stub: answers with what a test gives it, and remembers what it was asked. */
class StubOpeningTreeRepository implements OpeningTreeRepository {

    private Optional<Line> line = Optional.empty();
    private List<TreeMove> moves = List.of();
    List<String> askedForLine;
    String askedForColor;
    Filters askedFilters;

    void willReturn(Optional<Line> line, List<TreeMove> moves) {
        this.line = line;
        this.moves = moves;
        this.askedForLine = null;
        this.askedForColor = null;
    }

    @Override
    public Optional<Line> line(List<String> moves) {
        askedForLine = moves;
        return line;
    }

    @Override
    public List<TreeMove> movesFrom(String username, String color, long positionId, Filters filters) {
        askedForColor = color;
        askedFilters = filters;
        return moves;
    }
}
