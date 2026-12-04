package io.github.kalpkj.chessinsights.insights;

/** The games behind a position (#23): "show me the games". */
public interface GamesRepository {

    /**
     * The player's {@code limit} newest games with that colour that reached
     * the position, and how many there are in all. Each game once.
     */
    GamesList gamesReaching(String username, String color, long positionId, int limit, Filters filters);

    /** The same, with no filters. */
    default GamesList gamesReaching(String username, String color, long positionId, int limit) {
        return gamesReaching(username, color, positionId, limit, Filters.NONE);
    }
}
