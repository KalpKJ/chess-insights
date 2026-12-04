package io.github.kalpkj.chessinsights.insights;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * The player's games that reached a position (#23), with the position in the
 * address the same way as the opening tree's:
 * /players/{username}/games?color=white&moves=e2e4,e7e5
 */
@Controller
class GamesController {

    /** Enough to look through; the page says how many there are in all. */
    static final int SHOWN = 100;

    private final ImportedPlayerRepository players;
    private final OpeningTreeRepository tree;
    private final GamesRepository games;

    GamesController(ImportedPlayerRepository players, OpeningTreeRepository tree, GamesRepository games) {
        this.players = players;
        this.tree = tree;
        this.games = games;
    }

    @GetMapping("/players/{username}/games")
    ModelAndView games(@PathVariable String username,
                       @RequestParam(required = false) String color,
                       @RequestParam(defaultValue = "") String moves,
                       Filters filters) {
        ImportedPlayer player = players.require(username);
        String side = MovesParam.color(color);
        Optional<Line> line = MovesParam.parse(moves).flatMap(tree::line);
        if (line.isEmpty()) {
            return new ModelAndView("tree-not-found", HttpStatus.NOT_FOUND)
                    .addObject("player", player)
                    .addObject("color", side);
        }
        return new ModelAndView("games")
                .addObject("player", player)
                .addObject("color", side)
                .addObject("line", line.get())
                // The page's own ?color= picks the colour; the filters add the rest.
                .addObject("filters", filters.withoutColour())
                .addObject("keep", keep(side, line.get()))
                .addObject("list", games.gamesReaching(username, side, line.get().positionId(), SHOWN, filters.withoutColour()));
    }

    /** What the filter bar must send along: the colour and the position. */
    private static Map<String, String> keep(String side, Line line) {
        Map<String, String> keep = new LinkedHashMap<>();
        keep.put("color", side);
        keep.put("moves", line.moves());
        return keep;
    }
}
