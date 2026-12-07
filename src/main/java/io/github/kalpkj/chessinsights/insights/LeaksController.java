package io.github.kalpkj.chessinsights.insights;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/** An imported player's leaks, most costly first (#23). */
@Controller
class LeaksController {

    /** A list to work through, not a catalogue; the page says how many there are in all. */
    static final int SHOWN = 20;

    private final ImportedPlayerRepository players;
    private final LeaksRepository leaks;

    LeaksController(ImportedPlayerRepository players, LeaksRepository leaks) {
        this.players = players;
        this.leaks = leaks;
    }

    @GetMapping("/players/{username}/leaks")
    ModelAndView leaks(@PathVariable String username, Filters filters) {
        // Leaks come from results saved per time control and colour, not per day.
        Filters applied = filters.withoutDates();
        return new ModelAndView("leaks")
                .addObject("player", players.require(username))
                .addObject("filters", applied)
                .addObject("leaks", leaks.leaksOf(username, SHOWN, applied))
                .addObject("minGames", LeaksRepository.MIN_GAMES);
    }
}
