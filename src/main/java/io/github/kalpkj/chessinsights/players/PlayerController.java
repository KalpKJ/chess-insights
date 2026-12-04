package io.github.kalpkj.chessinsights.players;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

/**
 * An imported player's page: /players/{username}. The insights (#19–#23)
 * will hang off it, e.g. /players/{username}/results.
 */
@Controller
class PlayerController {

    private final ImportedPlayerRepository players;

    PlayerController(ImportedPlayerRepository players) {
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
