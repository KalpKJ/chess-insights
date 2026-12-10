package io.github.kalpkj.chessinsights.insights;

/**
 * How many drill cards are due today (#30), for the dashboard. The drills
 * package answers it; insights only knows this much, so the packages still
 * depend one way only.
 */
public interface DueDrills {

    int countDueToday(String username);
}
