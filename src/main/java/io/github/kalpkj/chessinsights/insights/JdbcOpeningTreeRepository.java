package io.github.kalpkj.chessinsights.insights;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link OpeningTreeRepository} by walking the position graph. */
@Repository
class JdbcOpeningTreeRepository implements OpeningTreeRepository {

    // A recursive query: the first SELECT is the starting position (step 0);
    // the second runs again and again, each time taking the last row and
    // following the next move in the array from it. It stops when a move
    // isn't found, or the array runs out (array[n + 1] is NULL, which matches
    // nothing). Each step is one lookup in the one_row_per_move index.
    private static final String LINE = """
            WITH RECURSIVE walk (step, position_id, san, uci) AS (
                SELECT 0, p.id, NULL::text, NULL::text
                FROM positions p
                WHERE p.fen = ?
              UNION ALL
                SELECT w.step + 1, m.to_position_id, m.san, m.uci
                FROM walk w
                JOIN moves m ON m.from_position_id = w.position_id
                            AND m.uci = (?::text[])[w.step + 1]
            )
            SELECT w.step, w.position_id, w.san, w.uci, p.fen, o.name AS opening
            FROM walk w
            JOIN positions p     ON p.id = w.position_id
            LEFT JOIN openings o ON o.id = p.opening_id
            ORDER BY w.step
            """;

    // From the position: its moves (one_row_per_move), the games that played
    // them (V11's index on game_moves.move_id), kept to the player's games
    // with that colour. count(DISTINCT ...) because a game can come back to
    // a position and play the same move again; it's still one game.
    private static final String MOVES = """
            WITH mine AS (
                SELECT pg.game_id, pg.outcome
                FROM player_games pg
                JOIN imported_players ip ON ip.player_id = pg.player_id
                JOIN players p           ON p.id = ip.player_id
                WHERE lower(p.username) = lower(?)
                  AND pg.color = ?
                %s
            )
            SELECT m.san,
                   m.uci,
                   count(DISTINCT mine.game_id)                                      AS games,
                   count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'win')  AS wins,
                   count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'draw') AS draws,
                   count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'loss') AS losses
            FROM moves m
            JOIN game_moves gm ON gm.move_id = m.id
            JOIN mine          ON mine.game_id = gm.game_id
            WHERE m.from_position_id = ?
            GROUP BY m.id, m.san, m.uci
            ORDER BY games DESC, m.san
            """.formatted(Filters.SQL);

    private final JdbcTemplate jdbc;

    JdbcOpeningTreeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Line> line(List<String> moves) {
        List<Walked> walk = jdbc.query(LINE, (row, rowNumber) -> new Walked(
                row.getInt("step"),
                row.getLong("position_id"),
                row.getString("san"),
                row.getString("uci"),
                row.getString("fen"),
                row.getString("opening")), Line.START, moves.toArray(String[]::new));
        if (walk.size() != moves.size() + 1) {
            return Optional.empty();  // stopped early: a move wasn't found
        }
        Walked end = walk.get(walk.size() - 1);
        List<TreeStep> steps = walk.stream().skip(1).map(w -> new TreeStep(w.step(), w.san(), w.uci())).toList();
        return Optional.of(new Line(end.positionId(), end.fen(), end.opening(), steps));
    }

    @Override
    public List<TreeMove> movesFrom(String username, String color, long positionId, Filters filters) {
        return jdbc.query(MOVES, (row, rowNumber) -> new TreeMove(
                row.getString("san"),
                row.getString("uci"),
                row.getInt("games"),
                row.getInt("wins"),
                row.getInt("draws"),
                row.getInt("losses")), Filters.join(username, color,
                        filters.withoutColour().sqlArgs(ZoneId.systemDefault()), positionId));
    }

    /** One row of the walk. */
    private record Walked(int step, long positionId, String san, String uci, String fen, String opening) {
    }
}
