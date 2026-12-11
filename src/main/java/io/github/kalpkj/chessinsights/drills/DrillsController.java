package io.github.kalpkj.chessinsights.drills;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.analysis.AnalysisRepository;
import io.github.kalpkj.chessinsights.analysis.Notation;
import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;
import io.github.kalpkj.chessinsights.web.Ownership;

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
    private final DrillScheduler scheduler;
    private final Ownership ownership;

    DrillsController(ImportedPlayerRepository players, DrillRepository drills, AnalysisRepository analyses,
            DrillScheduler scheduler, Ownership ownership) {
        this.players = players;
        this.drills = drills;
        this.analyses = analyses;
        this.scheduler = scheduler;
        this.ownership = ownership;
    }

    @GetMapping("/players/{username}/drills")
    ModelAndView drills(@PathVariable String username) {
        return new ModelAndView("drills")
                .addObject("player", players.require(username))
                .addObject("drills", drills.drillsOf(username))
                .addObject("due", scheduler.countDueToday(username))
                .addObject("streak", scheduler.streak(username));
    }

    /** The cards due today, most costly first, to work through one by one. */
    @GetMapping("/players/{username}/drills/due")
    ModelAndView due(@PathVariable String username) {
        ImportedPlayer player = players.require(username);
        Map<Long, Drill> byId = drills.drillsOf(username).stream()
                .collect(Collectors.toMap(Drill::id, Function.identity()));
        List<Drill> due = scheduler.dueToday(username).stream()
                .map(card -> byId.get(card.id())).filter(Objects::nonNull).toList();
        return new ModelAndView("drills-due").addObject("player", player).addObject("due", due);
    }

    /** Saves an answer, then shows the verdict; an illegal move is only refused. */
    @PostMapping("/players/{username}/drills/{id}")
    ModelAndView answer(@PathVariable String username, @PathVariable long id, @RequestParam String move) {
        ImportedPlayer player = players.require(username);
        Optional<Drill> found = drills.drill(username, id);
        Optional<Analysis> analysis = found.flatMap(drill -> analyses.find(drill.line().positionId()));
        if (analysis.isEmpty()) {
            return new ModelAndView("drill-not-found", HttpStatus.NOT_FOUND).addObject("player", player);
        }
        Drill drill = found.get();
        String fen = drill.line().fen();
        if (!Moves.isLegal(fen, move)) {
            return page(player, drill).addObject("board", DrillBoard.choosing(fen, drill.color(), null))
                    .addObject("illegal", true);
        }
        // Online, a visitor's answer is judged but not saved (#32): it isn't
        // their practice to move along.
        if (ownership.mayWrite()) {
            scheduler.answer(id, move, judge(drill, analysis.get(), move).right());
        }
        // 303: the browser follows with a GET, whatever the first request was.
        return new ModelAndView("redirect:/players/" + player.username() + "/drills/" + id + "?move=" + move,
                HttpStatus.SEE_OTHER);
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
        ModelAndView page = page(player, drill);
        if (move.length() <= 2) {
            return page.addObject("board", DrillBoard.choosing(fen, drill.color(), move));
        }
        if (!Moves.isLegal(fen, move)) {
            return page.addObject("board", DrillBoard.choosing(fen, drill.color(), null))
                    .addObject("illegal", true);
        }
        // The next card due today, not this one, to lead on to (#30).
        List<DueCard> due = scheduler.dueToday(username).stream().filter(card -> card.id() != id).toList();
        return page.addObject("board", DrillBoard.answered(fen, drill.color(), move))
                .addObject("answer", judge(drill, analysis.get(), move))
                .addObject("next", due.isEmpty() ? null : due.get(0))
                .addObject("left", due.size());
    }

    private static ModelAndView page(ImportedPlayer player, Drill drill) {
        return new ModelAndView("drill").addObject("player", player).addObject("drill", drill);
    }

    private static Answer judge(Drill drill, Analysis analysis, String move) {
        String usualUci = drill.usual() == null ? null : drill.usual().uci();
        return Answer.judge(analysis, move, Notation.san(drill.line().fen(), move), usualUci);
    }
}
