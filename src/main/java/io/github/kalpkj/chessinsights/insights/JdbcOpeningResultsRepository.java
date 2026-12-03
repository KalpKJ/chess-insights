package io.github.kalpkj.chessinsights.insights;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link OpeningResultsRepository} with one query. */
@Repository
class JdbcOpeningResultsRepository implements OpeningResultsRepository {

    // deepest: each game's last named position. It starts from the openings
    // and walks the graph backwards (positions <- moves <- game_moves), so it
    // only touches the ~12,000 plies that reached a named position, using the
    // V10 and V11 indexes, instead of all ~186,000 plies. DISTINCT ON keeps
    // each game's first row in ORDER BY's order: its highest ply.
    // The outer query is #19's, grouped by opening instead of time control.
    private static final String SQL = """
            WITH mine AS (
                SELECT pg.game_id, pg.color, pg.outcome
                FROM player_games pg
                JOIN imported_players ip ON ip.player_id = pg.player_id
                JOIN players p           ON p.id = ip.player_id
                WHERE lower(p.username) = lower(?)
            )
            , deepest AS (
                SELECT DISTINCT ON (gm.game_id) gm.game_id, o.name
                FROM openings o
                JOIN positions p   ON p.fen = o.fen
                JOIN moves m       ON m.to_position_id = p.id
                JOIN game_moves gm ON gm.move_id = m.id
                ORDER BY gm.game_id, gm.ply DESC
            )
            SELECT d.name,
                   mine.color,
                   count(*)                                      AS games,
                   count(*) FILTER (WHERE mine.outcome = 'win')  AS wins,
                   count(*) FILTER (WHERE mine.outcome = 'draw') AS draws,
                   count(*) FILTER (WHERE mine.outcome = 'loss') AS losses
            FROM mine
            JOIN deepest d ON d.game_id = mine.game_id
            GROUP BY d.name, mine.color
            ORDER BY d.name, mine.color DESC
            """;

    private final JdbcTemplate jdbc;

    JdbcOpeningResultsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<OpeningRow> openingResultsOf(String username) {
        return jdbc.query(SQL, (row, rowNumber) -> new OpeningRow(
                row.getString("name"),
                row.getString("color"),
                row.getInt("games"),
                row.getInt("wins"),
                row.getInt("draws"),
                row.getInt("losses")), username);
    }
}
