package io.github.kalpkj.chessinsights;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Checks the database is built by Flyway migrations when the app starts.
 *
 * Flyway keeps a table, flyway_schema_history, listing every migration file
 * it has applied. If that table exists, Flyway has run.
 */
@SpringBootTest
@ActiveProfiles("test")
class DatabaseMigrationsTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void flywayBuildsTheDatabaseAtStartUp() {
        // to_regclass returns NULL when no table has that name.
        Boolean historyExists = jdbc.queryForObject(
                "SELECT to_regclass('flyway_schema_history') IS NOT NULL", Boolean.class);

        assertThat(historyExists).isTrue();
    }
}
