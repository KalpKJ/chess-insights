package io.github.kalpkj.chessinsights.players;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * The one place that answers "never imported". A @ControllerAdvice applies to
 * every controller: when any of them throws {@link PlayerNotImportedException},
 * Spring calls this method instead of showing an error page.
 */
@ControllerAdvice
class PlayerNotImportedHandler {

    // Never imported: say so, with the right status code, so the address isn't
    // treated as a real page (by a browser's history, a search engine, or a test).
    @ExceptionHandler(PlayerNotImportedException.class)
    ModelAndView notImported(PlayerNotImportedException e) {
        return new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                .addObject("username", e.username());
    }
}
