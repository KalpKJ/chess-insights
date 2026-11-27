package io.github.kalpkj.chessinsights;

import java.time.OffsetDateTime;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Answers requests for the home page.
 *
 * For now the page only proves the whole chain works: browser to Java,
 * Java to PostgreSQL, and the answer back into HTML.
 */
@Controller
public class HomeController {

    private final JdbcTemplate jdbc;

    // Spring sees that this class needs a JdbcTemplate and passes one in.
    // It is already connected to the database named in application.properties.
    public HomeController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Runs when the browser asks for "/", the home page.
    @GetMapping("/")
    public String home(Model model) {
        // One query. The lambda turns the single result row into a Java record.
        DatabaseInfo info = jdbc.queryForObject(
                """
                SELECT current_database() AS name,
                       version()          AS version,
                       now()              AS checked_at
                """,
                (row, rowNumber) -> new DatabaseInfo(
                        row.getString("name"),
                        row.getString("version"),
                        row.getObject("checked_at", OffsetDateTime.class)));

        // Hand the record to the template under the name "db".
        model.addAttribute("db", info);

        // Show src/main/resources/templates/home.html.
        return "home";
    }

    /** What the home page shows about the database. */
    record DatabaseInfo(String name, String version, OffsetDateTime checkedAt) {
    }
}
