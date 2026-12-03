package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/** An imported player's rating over time, one chart per time control (#21). */
@Controller
class RatingsController {

    // Days are counted in the time zone of the computer the app runs on.
    private final ZoneId zone = ZoneId.systemDefault();

    private final ImportedPlayerRepository players;
    private final RatingsRepository ratings;

    RatingsController(ImportedPlayerRepository players, RatingsRepository ratings) {
        this.players = players;
        this.ratings = ratings;
    }

    @GetMapping("/players/{username}/ratings")
    ModelAndView ratings(@PathVariable String username) {
        return players.findByUsername(username)
                .map(player -> new ModelAndView("ratings")
                        .addObject("player", player)
                        .addObject("panels", panels(username)))
                .orElseGet(() -> new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                        .addObject("username", username));
    }

    /** One panel per time control, in the order the repository gave them (fastest first). */
    private List<Panel> panels(String username) {
        Map<String, BestRating> best = ratings.bestRatingsOf(username, zone).stream()
                .collect(Collectors.toMap(BestRating::timeClass, b -> b));
        // LinkedHashMap keeps the time controls in the order they first appear.
        Map<String, List<RatingPoint>> byTimeClass = ratings.dailyRatingsOf(username, zone).stream()
                .collect(Collectors.groupingBy(RatingPoint::timeClass, LinkedHashMap::new, Collectors.toList()));
        return byTimeClass.entrySet().stream()
                .map(e -> new Panel(e.getKey(), best.get(e.getKey()), RatingChart.of(e.getKey(), e.getValue())))
                .toList();
    }

    /** Everything the page shows for one time control. */
    record Panel(String timeClass, BestRating best, RatingChart chart) {
    }
}
