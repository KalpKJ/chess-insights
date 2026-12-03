package io.github.kalpkj.chessinsights.players;

import org.springframework.http.HttpStatus;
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
        return players.findByUsername(username)
                .map(player -> new ModelAndView("player").addObject("player", player))
                // Never imported: say so, with the right status code, so the
                // address isn't treated as a real page (by a browser's
                // history, a search engine, or a test).
                .orElseGet(() -> new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                        .addObject("username", username));
    }
}
