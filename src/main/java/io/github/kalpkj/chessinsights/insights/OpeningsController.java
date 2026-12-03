package io.github.kalpkj.chessinsights.insights;

import org.springframework.http.HttpStatus;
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
    ModelAndView openings(@PathVariable String username, @RequestParam(required = false) String sort) {
        return players.findByUsername(username)
                .map(player -> new ModelAndView("openings")
                        .addObject("player", player)
                        .addObject("table", OpeningTable.of(openings.openingResultsOf(username), OpeningSort.from(sort))))
                .orElseGet(() -> new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                        .addObject("username", username));
    }
}
