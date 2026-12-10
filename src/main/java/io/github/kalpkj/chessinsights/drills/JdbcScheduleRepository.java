package io.github.kalpkj.chessinsights.drills;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcScheduleRepository implements ScheduleRepository {

    private static final String PLAYER = "(SELECT id FROM players WHERE lower(username) = lower(?))";

    private final JdbcTemplate jdbc;

    JdbcScheduleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Integer box(long cardId) {
        // A list, not findFirst(): the box itself may be null, which a stream refuses.
        List<Integer> boxes = jdbc.query("SELECT box FROM drill_cards WHERE id = ?",
                (row, n) -> row.getObject("box", Integer.class), cardId);
        return boxes.isEmpty() ? null : boxes.get(0);
    }

    // One transaction: the answer and the card's new schedule land together.
    @Override
    @Transactional
    public void saveAnswer(long cardId, String uci, boolean right, Instant at, int box, LocalDate due) {
        jdbc.update("INSERT INTO drill_answers (card_id, uci, right_answer, answered_at) VALUES (?, ?, ?, ?)",
                cardId, uci, right, Timestamp.from(at));
        // A card answered before it was introduced counts as introduced today:
        // the day it's due less its box's interval.
        jdbc.update("""
                UPDATE drill_cards
                SET box = ?, due_on = ?, introduced_on = COALESCE(introduced_on, ?)
                WHERE id = ?
                """, box, Date.valueOf(due), Date.valueOf(due.minusDays(DrillScheduler.intervalDays(box))), cardId);
    }

    @Override
    public int introducedOn(String username, LocalDate day) {
        return jdbc.queryForObject("SELECT count(*) FROM drill_cards WHERE player_id = " + PLAYER
                + " AND introduced_on = ?", Integer.class, username, Date.valueOf(day));
    }

    @Override
    public int introduce(String username, LocalDate day, int count) {
        return jdbc.update("""
                UPDATE drill_cards SET box = 1, due_on = ?, introduced_on = ?
                WHERE id IN (
                    SELECT id FROM drill_cards
                    WHERE player_id = %s AND box IS NULL
                    ORDER BY cost DESC, id
                    LIMIT ?)
                """.formatted(PLAYER), Date.valueOf(day), Date.valueOf(day), username, count);
    }

    @Override
    public List<DueCard> due(String username, LocalDate day) {
        return jdbc.query("""
                SELECT id, box, due_on FROM drill_cards
                WHERE player_id = %s AND due_on <= ?
                ORDER BY cost DESC, id
                """.formatted(PLAYER), (row, n) -> new DueCard(row.getLong("id"), row.getInt("box"),
                        row.getDate("due_on").toLocalDate()), username, Date.valueOf(day));
    }
}
