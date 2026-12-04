package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the rows a test gives it. */
class StubResultsRepository implements ResultsRepository {

    private List<ResultRow> rows = List.of();

    Filters askedFilters;

    void willReturn(List<ResultRow> rows) {
        this.rows = rows;
    }

    @Override
    public List<ResultRow> resultsOf(String username, Filters filters) {
        askedFilters = filters;
        return rows;
    }
}
