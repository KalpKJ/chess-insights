package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the rows a test gives it. */
class StubResultsRepository implements ResultsRepository {

    private List<ResultRow> rows = List.of();

    void willReturn(List<ResultRow> rows) {
        this.rows = rows;
    }

    @Override
    public List<ResultRow> resultsOf(String username) {
        return rows;
    }
}
