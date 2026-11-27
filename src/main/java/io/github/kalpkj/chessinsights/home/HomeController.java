package io.github.kalpkj.chessinsights.home;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Answers requests for the home page.
 *
 * For now the page only proves the whole chain works: browser to Java,
 * Java to PostgreSQL, and the answer back into HTML. The SQL lives in
 * {@link JdbcDatabaseInfoRepository}; this class only deals with the web.
 */
@Controller
class HomeController {

    private final DatabaseInfoRepository databaseInfo;

    // Spring sees that this class needs a DatabaseInfoRepository, finds the
    // one class that implements it, and passes that in.
    HomeController(DatabaseInfoRepository databaseInfo) {
        this.databaseInfo = databaseInfo;
    }

    // Runs when the browser asks for "/", the home page.
    @GetMapping("/")
    String home(Model model) {
        // Hand the facts to the template under the name "db".
        model.addAttribute("db", databaseInfo.fetch());

        // Show src/main/resources/templates/home.html.
        return "home";
    }
}
