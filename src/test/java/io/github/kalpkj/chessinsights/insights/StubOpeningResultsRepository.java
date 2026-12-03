package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the rows a test gives it. */
class StubOpeningResultsRepository implements OpeningResultsRepository {

    private List<OpeningRow> rows = List.of();

    void willReturn(List<OpeningRow> rows) {
        this.rows = rows;
    }

    @Override
    public List<OpeningRow> openingResultsOf(String username) {
        return rows;
    }
}
