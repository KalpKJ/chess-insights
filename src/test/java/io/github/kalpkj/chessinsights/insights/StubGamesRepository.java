package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** A stub: answers with the games a test gives it, and remembers the colour asked for. */
class StubGamesRepository implements GamesRepository {

    private GamesList games = new GamesList(0, List.of());
    String askedForColor;
    Filters askedFilters;

    void willReturn(GamesList games) {
        this.games = games;
        this.askedForColor = null;
    }

    @Override
    public GamesList gamesReaching(String username, String color, long positionId, int limit, Filters filters) {
        askedForColor = color;
        askedFilters = filters;
        return games;
    }
}
