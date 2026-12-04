package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link ResultsRepository} with one query over the player_games view. */
@Repository
class JdbcResultsRepository implements ResultsRepository {

    // FILTER (WHERE ...) counts only the rows that match, inside one GROUP BY:
    // three counts in one pass instead of three queries.
    // The join to imported_players keeps it to imported players; groups with
    // no games can't appear, because GROUP BY only makes groups from rows.
    // array_position puts the time controls in speed order, not A to Z.
    private static final String SQL = """
            SELECT pg.color,
                   pg.time_class,
                   count(*)                                  AS games,
                   count(*) FILTER (WHERE pg.outcome = 'win')  AS wins,
                   count(*) FILTER (WHERE pg.outcome = 'draw') AS draws,
                   count(*) FILTER (WHERE pg.outcome = 'loss') AS losses
            FROM player_games pg
            JOIN imported_players ip ON ip.player_id = pg.player_id
            JOIN players p           ON p.id = ip.player_id
            WHERE lower(p.username) = lower(?)
            %s
            GROUP BY pg.color, pg.time_class
            ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], pg.time_class),
                     pg.color DESC
            """.formatted(Filters.SQL);

    private final JdbcTemplate jdbc;

    JdbcResultsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ResultRow> resultsOf(String username, Filters filters) {
        return jdbc.query(SQL, (row, rowNumber) -> new ResultRow(
                row.getString("color"),
                row.getString("time_class"),
                row.getInt("games"),
                row.getInt("wins"),
                row.getInt("draws"),
                row.getInt("losses")), filters.sqlArgsAfter(ZoneId.systemDefault(), username));
    }
}
