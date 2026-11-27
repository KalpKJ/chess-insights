package io.github.kalpkj.chessinsights.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

/**
 * A unit test: the controller on its own, as a plain Java object.
 * No Spring, no web server, no database, so it runs in milliseconds.
 */
class HomeControllerTest {

    private static final DatabaseInfo INFO =
            new DatabaseInfo("test_db", "PostgreSQL 17.0", LocalDateTime.of(2026, 11, 27, 9, 30));

    // The controller gets a stub instead of the real repository.
    private final HomeController controller = new HomeController(new StubDatabaseInfoRepository(INFO));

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
}
