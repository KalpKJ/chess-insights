package io.github.kalpkj.chessinsights.home;

import io.github.kalpkj.chessinsights.games.GameTotals;
import io.github.kalpkj.chessinsights.games.GameTotalsRepository;

/** A stub: hands back the totals the test gives it, which it can change. No database. */
class StubGameTotalsRepository implements GameTotalsRepository {

    private GameTotals answer;

    StubGameTotalsRepository(GameTotals answer) {
        this.answer = answer;
    }

    void willReturn(GameTotals answer) {
        this.answer = answer;
    }

    @Override
    public GameTotals fetch() {
        return answer;
    }
}
