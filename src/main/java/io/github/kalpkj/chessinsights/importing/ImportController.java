package io.github.kalpkj.chessinsights.importing;

import java.util.regex.Pattern;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException;
import io.github.kalpkj.chessinsights.chesscom.ChessComUnavailableException;

/**
 * The import page: a form to type a Chess.com username, and the outcome of
 * the last import.
 *
 * It follows Post/Redirect/Get: the form POSTs, the import runs, and the
 * answer is a redirect back to the page, carrying the outcome as "flash"
 * values that last for exactly one request. So reloading the page afterwards
 * shows it again instead of importing again.
 */
@Controller
class ImportController {

    /** What Chess.com allows in a username: 3 to 25 letters, digits, _ or -. */
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_-]{3,25}");

    private final ImportJobs jobs;

    ImportController(ImportJobs jobs) {
        this.jobs = jobs;
    }

    /**
     * The form, and, with ?username=, how that player's import is going.
     * Any flash values from the POST (a mistake, "already running") are
     * already in the model.
     */
    @GetMapping("/import")
    String page(@RequestParam(required = false) String username, Model model) {
        if (username != null) {
            model.addAttribute("username", username);
            jobs.progress(username).ifPresentOrElse(
                    progress -> addProgress(model, progress),
                    () -> model.addAttribute("noImport", true));
        }
        return "import";
    }

    /**
     * Just the progress part of the page, for HTMX to swap in every couple of
     * seconds (hx-get). Once the import is done, the part it sends no longer
     * asks again, so the polling stops by itself.
     */
    @GetMapping("/import/progress")
    String progress(@RequestParam String username, Model model) {
        model.addAttribute("username", username);
        jobs.progress(username).ifPresentOrElse(
                progress -> addProgress(model, progress),
                () -> model.addAttribute("noImport", true));
        return "import :: progress";
    }

    @PostMapping("/import")
    String importGames(@RequestParam String username, RedirectAttributes flash) {
        String typed = username.strip();
        flash.addFlashAttribute("username", typed);

        if (!USERNAME.matcher(typed).matches()) {
            flash.addFlashAttribute("error", "That isn’t a Chess.com username: "
                    + "they’re 3 to 25 letters, digits, _ or -.");
            return "redirect:/import";
        }
        if (!jobs.start(typed)) {
            flash.addFlashAttribute("notice", "An import for " + typed + " is already running: here’s how it’s going.");
        }
        // Answer at once; the import runs in the background (ImportJobs).
        // The address carries the username, so reloading shows its progress.
        // (It's been checked above: letters, digits, _ and - need no escaping.)
        return "redirect:/import?username=" + typed;
    }

    private static void addProgress(Model model, ImportProgress progress) {
        model.addAttribute("progress", progress);
        if (progress.summary() != null) {
            model.addAttribute("summary", progress.summary());
        }
        if (progress.error() != null) {
            model.addAttribute("error", messageFor(progress.error(), progress.username()));
        }
    }

    /** What went wrong, in plain words. */
    private static String messageFor(RuntimeException error, String username) {
        if (error instanceof ChessComPlayerNotFoundException) {
            return "Chess.com has no player called " + username + ". Check the spelling and try again.";
        }
        if (error instanceof ChessComUnavailableException) {
            return "Chess.com can’t be reached right now. "
                    + "Nothing was lost: try again in a minute, and games already stored are kept.";
        }
        return "The import stopped with an unexpected error. Games stored before it stopped are kept; "
                + "importing again carries on from there.";
    }
}
