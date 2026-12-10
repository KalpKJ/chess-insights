package io.github.kalpkj.chessinsights.drills;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCardRepository implements CardRepository {

    private final JdbcTemplate jdbc;

    JdbcCardRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ON CONFLICT ... DO UPDATE: an existing card keeps its date, box and
    // answers, and takes the new cost. xmax is 0 only on a row this statement
    // inserted (PostgreSQL's own bookkeeping), so it says whether it's new.
    @Override
    public boolean add(long playerId, String color, long positionId, double cost, Instant at) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                INSERT INTO drill_cards (player_id, color, position_id, cost, created_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT ON CONSTRAINT one_card_per_leak DO UPDATE SET cost = EXCLUDED.cost
                RETURNING xmax = 0
                """, Boolean.class, playerId, color, positionId, cost, Timestamp.from(at)));
    }

    @Override
    public List<DrillCard> cardsOf(String username) {
        return jdbc.query("""
                SELECT c.id, c.color, c.position_id, c.created_at
                FROM drill_cards c
                JOIN players p ON p.id = c.player_id
                WHERE lower(p.username) = lower(?)
                ORDER BY c.created_at, c.id
                """, (row, rowNumber) -> new DrillCard(row.getLong("id"), row.getString("color"),
                        row.getLong("position_id"), row.getTimestamp("created_at").toInstant()), username);
    }
}
