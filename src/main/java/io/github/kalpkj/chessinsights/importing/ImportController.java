package io.github.kalpkj.chessinsights.importing;

import java.util.regex.Pattern;

import org.springframework.stereotype.Controller;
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

    private final GameImporter importer;

    ImportController(GameImporter importer) {
        this.importer = importer;
    }

    @GetMapping("/import")
    String page() {
        // Any flash values from the POST are already in the model.
        return "import";
    }

    @PostMapping("/import")
    String importGames(@RequestParam String username, RedirectAttributes flash) {
        String typed = username.strip();
        flash.addFlashAttribute("username", typed);

        if (!USERNAME.matcher(typed).matches()) {
            flash.addFlashAttribute("error", "That isn’t a Chess.com username: "
                    + "they’re 3 to 25 letters, digits, _ or -.");
        } else {
            try {
                flash.addFlashAttribute("summary", importer.importGames(typed));
            } catch (ChessComPlayerNotFoundException e) {
                flash.addFlashAttribute("error", "Chess.com has no player called " + typed
                        + ". Check the spelling and try again.");
            } catch (ChessComUnavailableException e) {
                flash.addFlashAttribute("error", "Chess.com can’t be reached right now. "
                        + "Nothing was lost: try again in a minute, and games already stored are kept.");
            }
        }
        return "redirect:/import";
    }
}
