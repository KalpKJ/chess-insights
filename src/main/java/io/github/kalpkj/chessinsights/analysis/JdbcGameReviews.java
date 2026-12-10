package io.github.kalpkj.chessinsights.analysis;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import io.github.kalpkj.chessinsights.engine.EngineMove;

@Repository
class JdbcGameReviews implements GameReviews {

    // The start position (where the first move begins) and the position after
    // each move, minus those already evaluated. DISTINCT ON keeps a repeated
    // position once, at its first ply, and the outer ORDER BY puts them in
    // the game's order.
    private static final String WAITING = """
            SELECT position_id, fen FROM (
                SELECT DISTINCT ON (gp.position_id) gp.position_id, p.fen, gp.ply
                FROM (
                    SELECT m.from_position_id AS position_id, 0 AS ply
                    FROM game_moves gm JOIN moves m ON m.id = gm.move_id
                    WHERE gm.game_id = ? AND gm.ply = 1
                    UNION ALL
                    SELECT m.to_position_id, gm.ply
                    FROM game_moves gm JOIN moves m ON m.id = gm.move_id
                    WHERE gm.game_id = ?
                ) gp
                JOIN positions p ON p.id = gp.position_id
                LEFT JOIN position_evaluations e ON e.position_id = gp.position_id
                WHERE e.position_id IS NULL
                ORDER BY gp.position_id, gp.ply
            ) waiting
            ORDER BY ply
            """;

    private final JdbcTemplate jdbc;

    JdbcGameReviews(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PositionToReview> waiting(long gameId) {
        return jdbc.query(WAITING, (row, n) -> new PositionToReview(row.getLong("position_id"), row.getString("fen")),
                gameId, gameId);
    }

    @Override
    public void save(long positionId, String engineName, int depth, EngineMove best, String bestSan) {
        jdbc.update("""
                INSERT INTO position_evaluations
                    (position_id, engine, depth, best_uci, best_san, centipawns, mate, evaluated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, now())
                ON CONFLICT (position_id) DO NOTHING
                """, positionId, engineName, depth,
                best == null ? null : best.uci(), bestSan,
                best == null ? null : best.evaluation().centipawns(),
                best == null ? null : best.evaluation().mate());
    }
}
