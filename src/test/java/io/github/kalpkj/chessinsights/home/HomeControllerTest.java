package io.github.kalpkj.chessinsights.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import io.github.kalpkj.chessinsights.games.GameTotals;

/**
 * A unit test: the controller on its own, as a plain Java object.
 * No Spring, no web server, no database, so it runs in milliseconds.
 */
class HomeControllerTest {

    private static final DatabaseInfo INFO =
            new DatabaseInfo("test_db", "PostgreSQL 17.0", LocalDateTime.of(2026, 11, 27, 9, 30));

    private static final GameTotals TOTALS = new GameTotals(583, Instant.parse("2026-11-15T12:00:00Z"));

    // The controller gets stubs instead of the real repositories.
    private final HomeController controller =
            new HomeController(new StubDatabaseInfoRepository(INFO), new StubGameTotalsRepository(TOTALS));

    @Test
    void showsTheHomeTemplate() {
        String view = controller.home(new ExtendedModelMap());

        assertThat(view).isEqualTo("home");
    }

    @Test
    void givesTheTemplateTheDatabaseInfo() {
        ExtendedModelMap model = new ExtendedModelMap();

        controller.home(model);

        assertThat(model.getAttribute("db")).isEqualTo(INFO);
    }

    @Test
    void givesTheTemplateTheGameTotals() {
        ExtendedModelMap model = new ExtendedModelMap();

        controller.home(model);

        assertThat(model.getAttribute("totals")).isEqualTo(TOTALS);
    }
}
