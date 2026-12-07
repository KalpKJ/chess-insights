package io.github.kalpkj.chessinsights.insights;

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
 */
@Controller
class DashboardController {

    private final ImportedPlayerRepository players;

    DashboardController(ImportedPlayerRepository players) {
        this.players = players;
    }

    // {username} in the address becomes the method's username parameter.
    @GetMapping("/players/{username}")
    ModelAndView player(@PathVariable String username) {
        // require() throws if they were never imported; PlayerNotImportedHandler
        // turns that into the 404 page, for every player page at once.
        return new ModelAndView("player").addObject("player", players.require(username));
    }
}
