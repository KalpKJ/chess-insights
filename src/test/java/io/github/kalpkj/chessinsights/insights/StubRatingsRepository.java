package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.List;

/** A stub: answers with the ratings a test gives it. */
class StubRatingsRepository implements RatingsRepository {

    private List<RatingPoint> daily = List.of();
    private List<BestRating> best = List.of();

    void willReturn(List<RatingPoint> daily, List<BestRating> best) {
        this.daily = daily;
        this.best = best;
    }

    Filters askedFilters;

    @Override
    public List<RatingPoint> dailyRatingsOf(String username, ZoneId zone, Filters filters) {
        askedFilters = filters;
        return daily;
    }

    @Override
    public List<BestRating> bestRatingsOf(String username, ZoneId zone, Filters filters) {
        return best;
    }
}
