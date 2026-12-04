package io.github.kalpkj.chessinsights.insights;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/** An imported player's results by colour and time control (#19). */
@Controller
class ResultsController {

    private final ImportedPlayerRepository players;
    private final ResultsRepository results;

    ResultsController(ImportedPlayerRepository players, ResultsRepository results) {
        this.players = players;
        this.results = results;
    }

    @GetMapping("/players/{username}/results")
    ModelAndView results(@PathVariable String username, Filters filters) {
        return new ModelAndView("results")
                .addObject("player", players.require(username))
                .addObject("filters", filters)
                .addObject("rows", results.resultsOf(username, filters));
    }
}
