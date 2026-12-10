package io.github.kalpkj.chessinsights.drills;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.analysis.AnalysisRepository;
import io.github.kalpkj.chessinsights.analysis.Notation;
import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * A player's drill cards (#29), and each card's page. A card's page is one
 * address whose {@code move} says how far the answer has got: none, a
 * square ("g1", a piece chosen), or a move ("g1f3", answered). Every step is
 * a plain GET, so the back button undoes a click. Nothing is saved yet: the
 * schedule (#30) will record answers.
 */
@Controller
class DrillsController {

    private final ImportedPlayerRepository players;
    private final DrillRepository drills;
    private final AnalysisRepository analyses;

    DrillsController(ImportedPlayerRepository players, DrillRepository drills, AnalysisRepository analyses) {
        this.players = players;
        this.drills = drills;
        this.analyses = analyses;
    }

    @GetMapping("/players/{username}/drills")
    ModelAndView drills(@PathVariable String username) {
        return new ModelAndView("drills")
                .addObject("player", players.require(username))
                .addObject("drills", drills.drillsOf(username));
    }

    @GetMapping("/players/{username}/drills/{id}")
    ModelAndView drill(@PathVariable String username, @PathVariable long id,
                       @RequestParam(defaultValue = "") String move) {
        ImportedPlayer player = players.require(username);
        Optional<Drill> found = drills.drill(username, id);
        // Every card has an analysis (that's what made it); a card without
        // one could only come from a database edited by hand.
        Optional<Analysis> analysis = found.flatMap(drill -> analyses.find(drill.line().positionId()));
        if (analysis.isEmpty()) {
            return new ModelAndView("drill-not-found", HttpStatus.NOT_FOUND).addObject("player", player);
        }
        Drill drill = found.get();
        String fen = drill.line().fen();
        ModelAndView page = new ModelAndView("drill").addObject("player", player).addObject("drill", drill);
        if (move.length() <= 2) {
            return page.addObject("board", DrillBoard.choosing(fen, drill.color(), move));
        }
        if (!Moves.isLegal(fen, move)) {
            return page.addObject("board", DrillBoard.choosing(fen, drill.color(), null))
                    .addObject("illegal", true);
        }
        String usualUci = drill.usual() == null ? null : drill.usual().uci();
        return page.addObject("board", DrillBoard.answered(fen, drill.color(), move))
                .addObject("answer", Answer.judge(analysis.get(), move, Notation.san(fen, move), usualUci));
    }
}
