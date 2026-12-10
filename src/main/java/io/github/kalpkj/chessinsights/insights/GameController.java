package io.github.kalpkj.chessinsights.insights;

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
 * One game, replayed on a board (#26). Every position has its own address,
 * /players/{username}/games/{id}?ply=12, so stepping through works with plain
 * links: no JavaScript needed, and any position can be bookmarked. The arrow
 * keys are a small extra (static/js/replay.js).
 */
@Controller
class GameController {

    private final ImportedPlayerRepository players;
    private final GameReplayRepository games;

    GameController(ImportedPlayerRepository players, GameReplayRepository games) {
        this.players = players;
        this.games = games;
    }

    @GetMapping("/players/{username}/games/{id}")
    ModelAndView game(@PathVariable String username, @PathVariable long id,
                      @RequestParam(defaultValue = "0") int ply,
                      @RequestParam(defaultValue = "false") boolean flip) {
        ImportedPlayer player = players.require(username);
        Optional<Replay> found = games.replay(username, id);
        if (found.isEmpty()) {
            return new ModelAndView("game-not-found", HttpStatus.NOT_FOUND).addObject("player", player);
        }
        Replay game = found.get();
        int at = game.clamp(ply);
        // The board opens from the player's own side; "flip" turns it round.
        boolean whiteAtBottom = game.color().equals("white") != flip;
        ReplayMove last = game.lastMoveAt(at);
        return new ModelAndView("game")
                .addObject("player", player)
                .addObject("game", game)
                .addObject("ply", at)
                .addObject("flip", flip)
                .addObject("board", BoardView.of(game.fenAt(at), whiteAtBottom, last == null ? null : last.uci()))
                .addObject("description", game.describe(at));
    }
}
