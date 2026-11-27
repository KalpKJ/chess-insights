package io.github.kalpkj.chessinsights.home;

import java.time.OffsetDateTime;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link DatabaseInfoRepository} with SQL, through JdbcTemplate. */
@Repository
class JdbcDatabaseInfoRepository implements DatabaseInfoRepository {

    private static final String SQL = """
            SELECT current_database() AS name,
                   version()          AS version,
                   now()              AS checked_at
            """;

    private final JdbcTemplate jdbc;

    JdbcDatabaseInfoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public DatabaseInfo fetch() {
        // The lambda turns the single result row into a DatabaseInfo.
        return jdbc.queryForObject(SQL, (row, rowNumber) -> new DatabaseInfo(
                row.getString("name"),
                row.getString("version"),
                row.getObject("checked_at", OffsetDateTime.class)));
    }
}
