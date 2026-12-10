package io.github.kalpkj.chessinsights.insights;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link LeaksRepository} and {@link LeakPositions}, one query each. */
@Repository
class JdbcLeaksRepository implements LeaksRepository, LeakPositions {

    // leaks: the saved per-position results (V15, kept per time control by
    // V16) against the overall score with each colour. With a time-control
    // filter it reads that time control's rows and compares them with the
    // score in that time control; without one, the 'any' rows. Dates don't
    // apply: the saved results aren't kept per day. count(*) OVER () counts every row that passed the
    // WHERE before LIMIT cuts the list: the total, on every row.
    //
    // Then, for each leak shown, two LATERAL subqueries. A LATERAL subquery
    // runs once per row and can use that row's columns (l.position_id):
    // - reach and line: the newest game that reached the position, and its
    //   moves up to there, so the page can link to the position;
    // - usual: the move the player made most often from it. LEFT JOIN ...
    //   ON true keeps the leak when every game ended there (no move).
    // Then what the engine makes of that move (V18), if it has analysed the
    // position: a LEFT JOIN, so an unanalysed leak still shows.
    private static final String SQL = """
            WITH me AS (
                SELECT ip.player_id
                FROM imported_players ip
                JOIN players p ON p.id = ip.player_id
                WHERE lower(p.username) = lower(?)
            )
            , overall AS (
                SELECT pg.color,
                       avg(CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS score
                FROM player_games pg
                WHERE pg.player_id = (SELECT player_id FROM me)
                %s
                GROUP BY pg.color
            )
            , leaks AS (
                SELECT pr.color, pr.position_id, pr.games, pr.points, o.score AS overall,
                       pr.games * o.score - pr.points AS cost,
                       count(*) OVER () AS total
                FROM position_results pr
                JOIN overall o ON o.color = pr.color
                WHERE pr.player_id = (SELECT player_id FROM me)
                  AND pr.time_class = COALESCE(CAST(? AS text), 'any')
                  AND (CAST(? AS text) IS NULL OR pr.color = ?)
                  AND pr.games >= ?
                  AND pr.points < pr.games * o.score
                ORDER BY cost DESC, pr.position_id
                LIMIT ?
            )
            SELECT l.color, l.position_id, l.games, l.points, l.overall, l.total,
                   p.fen, op.name AS opening,
                   reach.game_id, line.sans, line.ucis,
                   usual.san AS usual_san, usual.uci AS usual_uci, usual.games AS usual_games,
                   ml.loss AS usual_loss
            FROM leaks l
            JOIN positions p      ON p.id = l.position_id
            LEFT JOIN openings op ON op.id = p.opening_id
            CROSS JOIN LATERAL (
                SELECT gm.game_id, gm.ply
                FROM moves m
                JOIN game_moves gm   ON gm.move_id = m.id
                JOIN player_games pg ON pg.game_id = gm.game_id
                WHERE m.to_position_id = l.position_id
                  AND pg.player_id = (SELECT player_id FROM me)
                  AND pg.color = l.color
                  AND (CAST(? AS text) IS NULL OR pg.time_class = ?)
                ORDER BY pg.ended_at DESC, gm.game_id DESC, gm.ply
                LIMIT 1
            ) reach
            CROSS JOIN LATERAL (
                SELECT array_agg(m.san ORDER BY gm.ply) AS sans,
                       array_agg(m.uci ORDER BY gm.ply) AS ucis
                FROM game_moves gm
                JOIN moves m ON m.id = gm.move_id
                WHERE gm.game_id = reach.game_id
                  AND gm.ply <= reach.ply
            ) line
            LEFT JOIN LATERAL (
                SELECT m.san, m.uci, count(DISTINCT gm.game_id) AS games
                FROM moves m
                JOIN game_moves gm   ON gm.move_id = m.id
                JOIN player_games pg ON pg.game_id = gm.game_id
                WHERE m.from_position_id = l.position_id
                  AND pg.player_id = (SELECT player_id FROM me)
                  AND pg.color = l.color
                  AND (CAST(? AS text) IS NULL OR pg.time_class = ?)
                GROUP BY m.id, m.san, m.uci
                ORDER BY games DESC, m.san
                LIMIT 1
            ) usual ON true
            LEFT JOIN move_losses ml ON ml.position_id = l.position_id AND ml.uci = usual.uci
            ORDER BY l.cost DESC, l.position_id
            """.formatted(Filters.SQL);

    // Every imported player's leaks, unfiltered: the same rule as above, for
    // all of them at once (overall is per player and colour), and only what
    // the engine analysis and the drill cards need: whose leak it is, where,
    // the usual move there and, once analysed, what that move loses.
    private static final String EVERY_LEAK = """
            WITH overall AS (
                SELECT pg.player_id, pg.color,
                       avg(CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS score
                FROM player_games pg
                JOIN imported_players ip ON ip.player_id = pg.player_id
                GROUP BY pg.player_id, pg.color
            )
            , leaks AS (
                SELECT pr.player_id, pr.color, pr.position_id,
                       pr.games * o.score - pr.points AS cost
                FROM position_results pr
                JOIN overall o ON o.player_id = pr.player_id AND o.color = pr.color
                WHERE pr.time_class = 'any'
                  AND pr.games >= ?
                  AND pr.points < pr.games * o.score
            )
            SELECT l.player_id, l.color, l.position_id, p.fen, usual.uci AS usual_uci, ml.loss AS usual_loss, l.cost
            FROM leaks l
            JOIN positions p ON p.id = l.position_id
            LEFT JOIN LATERAL (
                SELECT m.uci
                FROM moves m
                JOIN game_moves gm   ON gm.move_id = m.id
                JOIN player_games pg ON pg.game_id = gm.game_id
                WHERE m.from_position_id = l.position_id
                  AND pg.player_id = l.player_id
                  AND pg.color = l.color
                GROUP BY m.id, m.san, m.uci
                ORDER BY count(DISTINCT gm.game_id) DESC, m.san
                LIMIT 1
            ) usual ON true
            LEFT JOIN move_losses ml ON ml.position_id = l.position_id AND ml.uci = usual.uci
            ORDER BY l.cost DESC, l.position_id
            """;

    private final JdbcTemplate jdbc;

    JdbcLeaksRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Leaks leaksOf(String username, int limit, Filters filters) {
        String time = filters.timeClass();
        String color = filters.color();
        Filters applied = filters.withoutDates();
        List<Counted> rows = jdbc.query(SQL, (row, rowNumber) -> new Counted(leak(row), row.getInt("total")),
                Filters.join(username,
                        applied.sqlArgs(ZoneId.systemDefault()),  // overall score
                        time, color, color, MIN_GAMES, limit,      // leaks
                        time, time,                                // reach
                        time, time));                              // usual move
        int total = rows.isEmpty() ? 0 : rows.get(0).total();
        return new Leaks(total, rows.stream().map(Counted::leak).toList());
    }

    @Override
    public List<LeakPosition> everyLeak() {
        return jdbc.query(EVERY_LEAK, (row, rowNumber) -> new LeakPosition(row.getLong("player_id"),
                row.getString("color"), row.getLong("position_id"), row.getString("fen"),
                row.getString("usual_uci"), row.getObject("usual_loss", Integer.class), row.getDouble("cost")),
                MIN_GAMES);
    }

    /** One row: a leak, and the total that every row repeats. */
    private record Counted(Leak leak, int total) {
    }

    private static Leak leak(ResultSet row) throws SQLException {
        String[] sans = strings(row.getArray("sans"));
        String[] ucis = strings(row.getArray("ucis"));
        List<TreeStep> steps = new ArrayList<>();
        for (int i = 0; i < sans.length; i++) {
            steps.add(new TreeStep(i + 1, sans[i], ucis[i]));
        }
        Line line = new Line(row.getLong("position_id"), row.getString("fen"), row.getString("opening"), steps);
        String usualSan = row.getString("usual_san");
        UsualMove usual = usualSan == null ? null
                : new UsualMove(usualSan, row.getString("usual_uci"), row.getInt("usual_games"),
                        row.getObject("usual_loss", Integer.class));
        return new Leak(row.getString("color"), line, row.getInt("games"), row.getDouble("points"),
                row.getDouble("overall"), usual, row.getLong("game_id"));
    }

    private static String[] strings(Array array) throws SQLException {
        return (String[]) array.getArray();
    }
}
