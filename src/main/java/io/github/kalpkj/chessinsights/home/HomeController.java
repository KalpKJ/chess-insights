package io.github.kalpkj.chessinsights.home;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import io.github.kalpkj.chessinsights.games.GameTotalsRepository;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * Answers requests for the home page.
 *
 * It shows how many games are stored and when the latest one ended, and
 * proves the whole chain works: browser to Java, Java to PostgreSQL, and the
 * answer back into HTML. The SQL lives in the repositories; this class only
 * deals with the web.
 */
@Controller
class HomeController {

    private final DatabaseInfoRepository databaseInfo;
    private final GameTotalsRepository gameTotals;
    private final ImportedPlayerRepository importedPlayers;

    // Spring sees which repositories this class needs, finds the one class
    // implementing each, and passes them in.
    HomeController(DatabaseInfoRepository databaseInfo, GameTotalsRepository gameTotals,
            ImportedPlayerRepository importedPlayers) {
        this.databaseInfo = databaseInfo;
        this.gameTotals = gameTotals;
        this.importedPlayers = importedPlayers;
    }

    // Runs when the browser asks for "/", the home page.
    @GetMapping("/")
    String home(Model model) {
        // Hand the facts to the template under the name "db".
        model.addAttribute("db", databaseInfo.fetch());
        model.addAttribute("totals", gameTotals.fetch());
        model.addAttribute("players", importedPlayers.findAll());

        // Show src/main/resources/templates/home.html.
        return "home";
    }
}
