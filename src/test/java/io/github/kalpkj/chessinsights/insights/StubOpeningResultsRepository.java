package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the rows a test gives it. */
class StubOpeningResultsRepository implements OpeningResultsRepository {

    private List<OpeningRow> rows = List.of();

    Filters askedFilters;

    void willReturn(List<OpeningRow> rows) {
        this.rows = rows;
    }

    @Override
    public List<OpeningRow> openingResultsOf(String username, Filters filters) {
        askedFilters = filters;
        return rows;
    }
}
