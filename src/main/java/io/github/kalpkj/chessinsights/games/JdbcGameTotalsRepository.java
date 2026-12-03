package io.github.kalpkj.chessinsights.games;

import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link GameTotalsRepository} with one SQL query. */
@Repository
class JdbcGameTotalsRepository implements GameTotalsRepository {

    // An aggregate without GROUP BY always returns exactly one row: on an
    // empty table count(*) is 0 and max(...) is NULL.
    private static final String SQL = """
            SELECT count(*)      AS games,
                   max(ended_at) AS latest_ended_at
            FROM games
            """;

    private final JdbcTemplate jdbc;

    JdbcGameTotalsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public GameTotals fetch() {
        return jdbc.queryForObject(SQL, (row, rowNumber) -> {
            OffsetDateTime latest = row.getObject("latest_ended_at", OffsetDateTime.class);
            return new GameTotals(row.getLong("games"), latest == null ? null : latest.toInstant());
        });
    }
}
