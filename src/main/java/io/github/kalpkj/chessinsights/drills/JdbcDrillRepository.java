package io.github.kalpkj.chessinsights.drills;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import io.github.kalpkj.chessinsights.insights.Line;
import io.github.kalpkj.chessinsights.insights.TreeStep;

@Repository
class JdbcDrillRepository implements DrillRepository {

    // The player's cards (one, if an id is given), each with three LATERAL
    // lookups as on the leaks page (lesson 23), run once per card:
    // - reach and line: the newest of the player's games that reached the
    //   position with that colour, and its moves up to there. LEFT JOIN ...
    //   ON true: a card outlives its games, and then has no line;
    // - usual: the move they made there most often, with the points those
    //   games scored. DISTINCT first, so a game that reached the position
    //   twice counts once.
    private static final String SQL = """
            SELECT c.id, c.color, c.position_id, p.fen, op.name AS opening,
                   line.sans, line.ucis,
                   usual.san AS usual_san, usual.uci AS usual_uci, usual.games AS usual_games,
                   usual.points AS usual_points
            FROM drill_cards c
            JOIN players pl       ON pl.id = c.player_id
            JOIN positions p      ON p.id = c.position_id
            LEFT JOIN openings op ON op.id = p.opening_id
            LEFT JOIN LATERAL (
                SELECT gm.game_id, gm.ply
                FROM moves m
                JOIN game_moves gm   ON gm.move_id = m.id
                JOIN player_games pg ON pg.game_id = gm.game_id
                WHERE m.to_position_id = c.position_id
                  AND pg.player_id = c.player_id
                  AND pg.color = c.color
                ORDER BY pg.ended_at DESC, gm.game_id DESC, gm.ply
                LIMIT 1
            ) reach ON true
            LEFT JOIN LATERAL (
                SELECT array_agg(m.san ORDER BY gm.ply) AS sans,
                       array_agg(m.uci ORDER BY gm.ply) AS ucis
                FROM game_moves gm
                JOIN moves m ON m.id = gm.move_id
                WHERE gm.game_id = reach.game_id
                  AND gm.ply <= reach.ply
            ) line ON true
            LEFT JOIN LATERAL (
                SELECT m.san, m.uci, count(*) AS games,
                       sum(CASE played.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS points
                FROM (
                    SELECT DISTINCT m.id AS move_id, gm.game_id, pg.outcome
                    FROM moves m
                    JOIN game_moves gm   ON gm.move_id = m.id
                    JOIN player_games pg ON pg.game_id = gm.game_id
                    WHERE m.from_position_id = c.position_id
                      AND pg.player_id = c.player_id
                      AND pg.color = c.color
                ) played
                JOIN moves m ON m.id = played.move_id
                GROUP BY m.id, m.san, m.uci
                ORDER BY games DESC, m.san
                LIMIT 1
            ) usual ON true
            WHERE lower(pl.username) = lower(?)
              AND (CAST(? AS bigint) IS NULL OR c.id = ?)
            ORDER BY c.created_at, c.id
            """;

    private final JdbcTemplate jdbc;

    JdbcDrillRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Drill> drillsOf(String username) {
        return jdbc.query(SQL, (row, rowNumber) -> drill(row), username, null, null);
    }

    @Override
    public Optional<Drill> drill(String username, long id) {
        return jdbc.query(SQL, (row, rowNumber) -> drill(row), username, id, id).stream().findFirst();
    }

    private static Drill drill(ResultSet row) throws SQLException {
        String[] sans = strings(row.getArray("sans"));
        String[] ucis = strings(row.getArray("ucis"));
        List<TreeStep> steps = new ArrayList<>();
        for (int i = 0; i < sans.length; i++) {
            steps.add(new TreeStep(i + 1, sans[i], ucis[i]));
        }
        Line line = new Line(row.getLong("position_id"), row.getString("fen"), row.getString("opening"), steps);
        String usualSan = row.getString("usual_san");
        UsualResult usual = usualSan == null ? null : new UsualResult(usualSan, row.getString("usual_uci"),
                row.getInt("usual_games"), row.getDouble("usual_points"));
        return new Drill(row.getLong("id"), row.getString("color"), line, usual);
    }

    private static String[] strings(Array array) throws SQLException {
        return array == null ? new String[0] : (String[]) array.getArray();
    }
}
