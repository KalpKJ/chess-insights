package io.github.kalpkj.chessinsights.insights;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * An imported player's opening tree (#22). The address says where in the
 * tree you are: /players/{username}/tree?color=white&moves=e2e4,e7e5
 */
@Controller
class OpeningTreeController {

    /** A move in UCI: from-square, to-square, and a promotion piece if any. */
    private static final Pattern UCI = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");

    /** Far longer than any real game: past it, the address is made up. */
    private static final int MAX_MOVES = 600;

    private final ImportedPlayerRepository players;
    private final OpeningTreeRepository tree;

    OpeningTreeController(ImportedPlayerRepository players, OpeningTreeRepository tree) {
        this.players = players;
        this.tree = tree;
    }

    @GetMapping("/players/{username}/tree")
    ModelAndView tree(@PathVariable String username,
                      @RequestParam(required = false) String color,
                      @RequestParam(defaultValue = "") String moves) {
        Optional<ImportedPlayer> player = players.findByUsername(username);
        if (player.isEmpty()) {
            return new ModelAndView("player-not-found", HttpStatus.NOT_FOUND).addObject("username", username);
        }
        String side = "black".equals(color) ? "black" : "white";
        Optional<Line> line = parse(moves).flatMap(tree::line);
        if (line.isEmpty()) {
            return new ModelAndView("tree-not-found", HttpStatus.NOT_FOUND)
                    .addObject("player", player.get())
                    .addObject("color", side);
        }
        return new ModelAndView("tree")
                .addObject("player", player.get())
                .addObject("color", side)
                .addObject("line", line.get())
                .addObject("moves", tree.movesFrom(username, side, line.get().positionId()));
    }

    /** "e2e4,e7e5" as a list, or empty if any part isn't a move in UCI. */
    private static Optional<List<String>> parse(String moves) {
        if (moves.isEmpty()) {
            return Optional.of(List.of());
        }
        List<String> parts = Arrays.asList(moves.split(",", -1));
        boolean valid = parts.size() <= MAX_MOVES && parts.stream().allMatch(part -> UCI.matcher(part).matches());
        return valid ? Optional.of(parts) : Optional.empty();
    }
}
