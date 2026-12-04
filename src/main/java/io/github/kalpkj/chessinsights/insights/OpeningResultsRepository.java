package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** An imported player's results, grouped by opening and colour (#20). */
public interface OpeningResultsRepository {

    /**
     * One row per opening and colour the player has games in, whatever the
     * number of games, A to Z, White before Black. A game's opening is the
     * deepest named position it reached; a game that reached none is left
     * out. Empty for someone never imported.
     */
    List<OpeningRow> openingResultsOf(String username, Filters filters);

    /** The same, with no filters. */
    default List<OpeningRow> openingResultsOf(String username) {
        return openingResultsOf(username, Filters.NONE);
    }
}
