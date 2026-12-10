package io.github.kalpkj.chessinsights.analysis;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import io.github.kalpkj.chessinsights.engine.Evaluation;

@Repository
class JdbcAnalysisRepository implements AnalysisRepository {

    private final JdbcTemplate jdbc;

    JdbcAnalysisRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // One transaction: a page never sees the new analysis with the old moves.
    @Override
    @Transactional
    public void save(Analysis analysis) {
        jdbc.update("""
                INSERT INTO position_analyses (position_id, engine, depth, analysed_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (position_id) DO UPDATE
                SET engine = EXCLUDED.engine, depth = EXCLUDED.depth, analysed_at = EXCLUDED.analysed_at
                """, analysis.positionId(), analysis.engine(), analysis.depth(), Timestamp.from(analysis.analysedAt()));
        jdbc.update("DELETE FROM analysed_moves WHERE position_id = ?", analysis.positionId());
        for (AnalysedMove move : analysis.moves()) {
            jdbc.update("""
                    INSERT INTO analysed_moves (position_id, uci, san, rank, centipawns, mate)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, analysis.positionId(), move.uci(), move.san(), move.rank(),
                    move.evaluation().centipawns(), move.evaluation().mate());
        }
    }

    @Override
    public Optional<Analysis> find(long positionId) {
        // Ranked moves first, in rank order; then those evaluated on their own (NULLS LAST).
        List<AnalysedMove> moves = jdbc.query("""
                SELECT uci, san, rank, centipawns, mate
                FROM analysed_moves
                WHERE position_id = ?
                ORDER BY rank NULLS LAST, uci
                """, (row, rowNumber) -> move(row), positionId);
        return jdbc.query("""
                SELECT position_id, engine, depth, analysed_at
                FROM position_analyses
                WHERE position_id = ?
                """, (row, rowNumber) -> new Analysis(row.getLong("position_id"), row.getString("engine"),
                        row.getInt("depth"), row.getTimestamp("analysed_at").toInstant(), moves), positionId)
                .stream().findFirst();
    }

    @Override
    public boolean needsAnalysis(long positionId, String usualUci) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT NOT EXISTS (SELECT 1 FROM position_analyses WHERE position_id = ?)
                    OR (CAST(? AS text) IS NOT NULL
                        AND NOT EXISTS (SELECT 1 FROM analysed_moves WHERE position_id = ? AND uci = ?))
                """, Boolean.class, positionId, usualUci, positionId, usualUci));
    }

    private static AnalysedMove move(ResultSet row) throws SQLException {
        Integer rank = row.getObject("rank", Integer.class);
        Integer centipawns = row.getObject("centipawns", Integer.class);
        Integer mate = row.getObject("mate", Integer.class);
        return new AnalysedMove(row.getString("uci"), row.getString("san"), rank, new Evaluation(centipawns, mate));
    }
}
