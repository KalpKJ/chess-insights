package io.github.kalpkj.chessinsights;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Checks the database is built by Flyway migrations when the app starts.
 *
 * Flyway keeps a table, flyway_schema_history, listing every migration file
 * it has applied.
 */
@SpringBootTest
@ActiveProfiles("test")
class DatabaseMigrationsTest {

    // Ties these tests to Flyway itself. Without the Flyway library this file
    // doesn't compile; with Flyway switched off in the settings, Spring has
    // no Flyway to put here. Either way the tests fail. Checking for the
    // history table alone wouldn't catch that: the table stays in the test
    // database after the first run.
    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void appliesEveryMigrationAtStartUp() {
        assertThat(flyway.info().pending())
                .as("migrations Flyway found but hasn't applied")
                .isEmpty();
    }

    @Test
    void recordsWhatItAppliedInTheHistoryTable() {
        // to_regclass returns NULL when no table has that name.
        Boolean historyExists = jdbc.queryForObject(
                "SELECT to_regclass('flyway_schema_history') IS NOT NULL", Boolean.class);

        assertThat(historyExists).isTrue();
    }
}
