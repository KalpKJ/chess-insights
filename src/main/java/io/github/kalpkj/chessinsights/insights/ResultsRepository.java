package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** An imported player's results, grouped by colour and time control (#19). */
public interface ResultsRepository {

    /**
     * One row per colour and time control the player has games in, fastest
     * time control first, White before Black. Empty for someone never imported.
     */
    List<ResultRow> resultsOf(String username, Filters filters);

    /** The same, with no filters. */
    default List<ResultRow> resultsOf(String username) {
        return resultsOf(username, Filters.NONE);
    }
}
