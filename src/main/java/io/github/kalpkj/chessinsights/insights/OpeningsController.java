package io.github.kalpkj.chessinsights.insights;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/** An imported player's results by opening and colour (#20). */
@Controller
class OpeningsController {

    private final ImportedPlayerRepository players;
    private final OpeningResultsRepository openings;

    OpeningsController(ImportedPlayerRepository players, OpeningResultsRepository openings) {
        this.players = players;
        this.openings = openings;
    }

    @GetMapping("/players/{username}/openings")
    ModelAndView openings(@PathVariable String username, @RequestParam(required = false) String sort,
            Filters filters) {
        OpeningSort order = OpeningSort.from(sort);
        return new ModelAndView("openings")
                .addObject("player", players.require(username))
                .addObject("filters", filters)
                // The filter bar's form sends the sort along, so filtering keeps it.
                .addObject("keep", Map.of("sort", order.param()))
                .addObject("table", OpeningTable.of(openings.openingResultsOf(username, filters), order));
    }
}
