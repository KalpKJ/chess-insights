package io.github.kalpkj.chessinsights.insights;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * An imported player's page, /players/{username}: the dashboard (#25), with
 * every insight page hanging off it (/players/{username}/results, ...). It
 * lives in insights because it shows them; insights depends on players, never
 * the other way round.
 *
 * It asks the existing insight queries for a little of each, passing each the
 * filters it can use.
 */
@Controller
class DashboardController {

    /** The rating trend covers this many days, today included, unless dates are chosen. */
    static final int TREND_DAYS = 90;

    /** The leaks the dashboard shows; the leaks page has the rest. */
    static final int TOP_LEAKS = 3;

    private final ImportedPlayerRepository players;
    private final ResultsRepository results;
    private final RatingsRepository ratings;
    private final LeaksRepository leaks;
    private final Practice practice;
    private final Clock clock;

    DashboardController(ImportedPlayerRepository players, ResultsRepository results, RatingsRepository ratings,
            LeaksRepository leaks, Practice practice, Clock clock) {
        this.players = players;
        this.results = results;
        this.ratings = ratings;
        this.leaks = leaks;
        this.practice = practice;
        this.clock = clock;
    }

    // {username} in the address becomes the method's username parameter.
    @GetMapping("/players/{username}")
    ModelAndView player(@PathVariable String username, Filters filters) {
        // require() throws if they were never imported; PlayerNotImportedHandler
        // turns that into the 404 page, for every player page at once.
        var player = players.require(username);
        List<ColourScore> scores = ColourScore.of(results.resultsOf(username, filters));
        return new ModelAndView("player")
                .addObject("player", player)
                .addObject("filters", filters)
                .addObject("scores", scores)
                .addObject("games", scores.stream().mapToInt(ColourScore::games).sum())
                .addObject("trends", trends(username, filters))
                .addObject("trendDays", TREND_DAYS)
                .addObject("leaks", leaks.leaksOf(username, TOP_LEAKS, filters.withoutDates()))
                .addObject("due", practice.countDueToday(username))
                .addObject("streak", practice.streak(username));
    }

    /** One small trend per time control, over the chosen days or the last 90. */
    private List<Sparkline> trends(String username, Filters filters) {
        // Days where the app runs, as on the rating page; "now" from the clock,
        // so a test can stop it.
        ZoneId zone = ZoneId.systemDefault();
        Filters window = filters.withoutColour();
        if (filters.from() == null && filters.to() == null) {
            LocalDate today = LocalDate.ofInstant(clock.instant(), zone);
            window = new Filters(window.timeClass(), null, today.minusDays(TREND_DAYS - 1), null);
        }
        // LinkedHashMap keeps the time controls in the order the query gives them (fastest first).
        Map<String, List<RatingPoint>> byTimeClass = ratings.dailyRatingsOf(username, zone, window).stream()
                .collect(Collectors.groupingBy(RatingPoint::timeClass, LinkedHashMap::new, Collectors.toList()));
        return byTimeClass.entrySet().stream().map(e -> Sparkline.of(e.getKey(), e.getValue())).toList();
    }
}
