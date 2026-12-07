package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the leaks a test gives it. */
class StubLeaksRepository implements LeaksRepository {

    private Leaks leaks = new Leaks(0, List.of());

    void willReturn(Leaks leaks) {
        this.leaks = leaks;
    }

    Filters askedFilters;
    int askedLimit;

    @Override
    public Leaks leaksOf(String username, int limit, Filters filters) {
        askedFilters = filters;
        askedLimit = limit;
        return leaks;
    }
}
