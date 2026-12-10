package io.github.kalpkj.chessinsights.insights;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
 * links: no JavaScript needed, and any position can be bookmarked. With
 * scripts, replay.js steps through the positions on a draggable-style board
 * without reloading.
 *
 * Opening a game asks for its review (#29 follow-up): Stockfish judges each
 * move in the background, and the page polls until it's done.
 */
@Controller
class GameController {

    private final ImportedPlayerRepository players;
    private final GameReplayRepository games;
    private final ApplicationEventPublisher events;
    private final boolean engineSetUp;

    GameController(ImportedPlayerRepository players, GameReplayRepository games, ApplicationEventPublisher events,
            @Value("${stockfish.path:}") String stockfishPath) {
        this.players = players;
        this.games = games;
        this.events = events;
        this.engineSetUp = !stockfishPath.isBlank();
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
        if (!game.reviewed()) {
            events.publishEvent(new GameOpened(id));
        }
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
                .addObject("description", game.describe(at))
                .addObject("note", last == null ? null : last.note())
                .addObject("engineSetUp", engineSetUp);
    }

    /**
     * How far the review has got, polled by the page every few seconds
     * (htmx). Once it's done, HX-Refresh tells htmx to reload the page, which
     * then shows every move judged.
     */
    @GetMapping("/players/{username}/games/{id}/review")
    Object review(@PathVariable String username, @PathVariable long id) {
        ImportedPlayer player = players.require(username);
        Optional<Replay> found = games.replay(username, id);
        if (found.isEmpty()) {
            return new ModelAndView("game-not-found", HttpStatus.NOT_FOUND).addObject("player", player);
        }
        Replay game = found.get();
        if (game.reviewed()) {
            return ResponseEntity.noContent().header("HX-Refresh", "true").build();
        }
        return new ModelAndView("game :: review-status").addObject("player", player).addObject("game", game);
    }
}
