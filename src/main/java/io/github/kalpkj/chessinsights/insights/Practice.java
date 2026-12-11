package io.github.kalpkj.chessinsights.insights;

/**
 * The dashboard's view of practice: how many drill cards are due today
 * (#30), and the practice streak (#31). The drills package answers it;
 * insights only knows this much, so the packages still depend one way only.
 */
public interface Practice {

    int countDueToday(String username);

    Streak streak(String username);
}
