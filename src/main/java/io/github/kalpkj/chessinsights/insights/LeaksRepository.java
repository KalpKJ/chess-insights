package io.github.kalpkj.chessinsights.insights;

/** A player's leaks (#23), from the position_results view (V15). */
public interface LeaksRepository {

    /** Positions reached in at least this many games count; fewer is mostly luck. */
    int MIN_GAMES = 5;

    /**
     * The player's {@code limit} most costly leaks, and how many there are in
     * all. None for someone never imported.
     */
    Leaks leaksOf(String username, int limit, Filters filters);

    /** The same, with no filters. */
    default Leaks leaksOf(String username, int limit) {
        return leaksOf(username, limit, Filters.NONE);
    }
}
