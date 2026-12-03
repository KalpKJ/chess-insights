package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the leaks a test gives it. */
class StubLeaksRepository implements LeaksRepository {

    private Leaks leaks = new Leaks(0, List.of());

    void willReturn(Leaks leaks) {
        this.leaks = leaks;
    }

    @Override
    public Leaks leaksOf(String username, int limit) {
        return leaks;
    }
}
