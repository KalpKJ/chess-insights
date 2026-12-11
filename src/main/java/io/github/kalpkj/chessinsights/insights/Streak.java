package io.github.kalpkj.chessinsights.insights;

/**
 * Days in a row with at least one drill answered (#31), in local days.
 *
 * @param current the run ending today, or yesterday if there's been no
 *                practice yet today; 0 once a whole day is missed
 * @param longest the longest run ever
 */
public record Streak(int current, int longest) {

    /** In words, the same wherever it's shown. */
    public String describe() {
        if (current > 0) {
            return current + "-day practice streak, longest " + days(longest);
        }
        return longest == 0 ? "No practice streak yet: answer a card to start one"
                : "No practice streak today: answer a card to start one, longest " + days(longest);
    }

    private static String days(int count) {
        return count == 1 ? "1 day" : count + " days";
    }
}
