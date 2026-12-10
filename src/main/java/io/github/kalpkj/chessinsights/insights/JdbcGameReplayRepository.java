package io.github.kalpkj.chessinsights.insights;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link GameReplayRepository} with two short queries: the game, then its moves. */
@Repository
class JdbcGameReplayRepository implements GameReplayRepository {

    // The game, only if the imported player played it: the join to
    // player_games on their name is what refuses anyone else's game.
    private static final String GAME = """
            SELECT g.id, g.url, g.ended_at, g.time_class, g.result, g.ended_by,
                   w.username AS white, g.white_rating, b.username AS black, g.black_rating,
                   pg.color
            FROM games g
            JOIN players w           ON w.id = g.white_player_id
            JOIN players b           ON b.id = g.black_player_id
            JOIN player_games pg     ON pg.game_id = g.id
            JOIN imported_players ip ON ip.player_id = pg.player_id
            JOIN players p           ON p.id = pg.player_id
            WHERE g.id = ?
              AND lower(p.username) = lower(?)
            """;

    // Every move in order, with the position it leads to (lesson 5's graph).
    private static final String MOVES = """
            SELECT gm.ply, m.san, m.uci, p.fen
            FROM game_moves gm
            JOIN moves m     ON m.id = gm.move_id
            JOIN positions p ON p.id = m.to_position_id
            WHERE gm.game_id = ?
            ORDER BY gm.ply
            """;

    private final JdbcTemplate jdbc;

    JdbcGameReplayRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Replay> replay(String username, long gameId) {
        List<ReplayMove> moves = jdbc.query(MOVES, (row, n) -> new ReplayMove(
                row.getInt("ply"), row.getString("san"), row.getString("uci"), row.getString("fen")), gameId);
        return jdbc.query(GAME, (row, n) -> new Replay(
                row.getLong("id"),
                row.getString("url"),
                row.getTimestamp("ended_at").toInstant(),
                row.getString("time_class"),
                row.getString("result"),
                row.getString("ended_by"),
                row.getString("white"),
                row.getInt("white_rating"),
                row.getString("black"),
                row.getInt("black_rating"),
                row.getString("color"),
                moves), gameId, username).stream().findFirst();
    }
}
