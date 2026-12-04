package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.List;

/**
 * An imported player's rating over time (#21). The rating stored with a game
 * is the rating after it. Days are counted in the given time zone, since a
 * game at 21:00 in Winnipeg is already the next day in UTC.
 */
public interface RatingsRepository {

    /** One point per time control per day played, fastest time control first, then by day. */
    List<RatingPoint> dailyRatingsOf(String username, ZoneId zone, Filters filters);

    /** The same, with no filters. */
    default List<RatingPoint> dailyRatingsOf(String username, ZoneId zone) {
        return dailyRatingsOf(username, zone, Filters.NONE);
    }

    /** The best rating per time control, fastest first. */
    List<BestRating> bestRatingsOf(String username, ZoneId zone, Filters filters);

    /** The same, with no filters. */
    default List<BestRating> bestRatingsOf(String username, ZoneId zone) {
        return bestRatingsOf(username, zone, Filters.NONE);
    }
}
