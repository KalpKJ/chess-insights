package io.github.kalpkj.chessinsights.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * An integration test: runs the real SQL against a real PostgreSQL, the
 * chess_insights_test database. SQL is never tested with a stub, because
 * the SQL is the thing being tested.
 *
 * @JdbcTest starts only the database part of the app and runs each test in
 * a transaction that is rolled back afterwards, so tests leave no trace.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // use PostgreSQL, not an in-memory stand-in
@ActiveProfiles("test") // reads application-test.properties: the test database
class JdbcDatabaseInfoRepositoryTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void readsTheDatabaseFacts() {
        DatabaseInfoRepository repository = new JdbcDatabaseInfoRepository(jdbc);

        DatabaseInfo info = repository.fetch();

        assertThat(info.name()).isEqualTo("chess_insights_test");
        assertThat(info.version()).startsWith("PostgreSQL");
        assertThat(info.checkedAt()).isCloseTo(LocalDateTime.now(), within(1, ChronoUnit.MINUTES));
    }
}
