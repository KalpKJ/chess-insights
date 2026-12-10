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

    // ON CONFLICT DO NOTHING: an existing card stays as it was (its date, and
    // later its history), and the row count says whether one was added.
    @Override
    public boolean add(long playerId, String color, long positionId, Instant at) {
        return jdbc.update("""
                INSERT INTO drill_cards (player_id, color, position_id, created_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT ON CONSTRAINT one_card_per_leak DO NOTHING
                """, playerId, color, positionId, Timestamp.from(at)) == 1;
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
