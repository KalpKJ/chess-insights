package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link GamesRepository}: the position graph walked backwards. */
@Repository
class JdbcGamesRepository implements GamesRepository {

    // scripts/queries/games-reaching-a-position.sql, kept to the player's
    // games with one colour: position <- moves into it (V10's index) <- the
    // games that played them (V11's). GROUP BY game: a game that comes back to
    // the position is one game, and min(ply) is when it first got there. count(*) OVER () is the total before LIMIT.
    private static final String SQL = """
            WITH reached AS (
                SELECT gm.game_id, min(gm.ply) AS ply
                FROM moves m
                JOIN game_moves gm ON gm.move_id = m.id
                WHERE m.to_position_id = ?
                GROUP BY gm.game_id
            )
            SELECT g.id, r.ply, g.url, pg.ended_at, pg.time_class, opp.username AS opponent,
                   pg.opponent_rating, pg.outcome,
                   count(*) OVER () AS total
            FROM reached r
            JOIN player_games pg     ON pg.game_id = r.game_id
            JOIN imported_players ip ON ip.player_id = pg.player_id
            JOIN players p           ON p.id = pg.player_id
            JOIN players opp         ON opp.id = pg.opponent_id
            JOIN games g             ON g.id = pg.game_id
            WHERE lower(p.username) = lower(?)
              AND pg.color = ?
            %s
            ORDER BY pg.ended_at DESC, pg.game_id DESC
            LIMIT ?
            """.formatted(Filters.SQL);

    private final JdbcTemplate jdbc;

    JdbcGamesRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public GamesList gamesReaching(String username, String color, long positionId, int limit, Filters filters) {
        List<Counted> rows = jdbc.query(SQL, (row, rowNumber) -> new Counted(new GameSummary(
                row.getLong("id"),
                row.getInt("ply"),
                row.getString("url"),
                row.getTimestamp("ended_at").toInstant(),
                row.getString("time_class"),
                row.getString("opponent"),
                row.getInt("opponent_rating"),
                row.getString("outcome")), row.getInt("total")), Filters.join(positionId, username, color,
                        filters.withoutColour().sqlArgs(ZoneId.systemDefault()), limit));
        int total = rows.isEmpty() ? 0 : rows.get(0).total();
        return new GamesList(total, rows.stream().map(Counted::game).toList());
    }

    /** One row: a game, and the total that every row repeats. */
    private record Counted(GameSummary game, int total) {
    }
}
