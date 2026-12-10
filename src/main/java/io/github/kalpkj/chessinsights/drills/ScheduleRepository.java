package io.github.kalpkj.chessinsights.drills;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Card schedules and answers (V21). The rules are DrillScheduler's. */
public interface ScheduleRepository {

    /** The card's box, or null if it hasn't been introduced (or doesn't exist). */
    Integer box(long cardId);

    /** Saves an answer and the card's new box and day, together. */
    void saveAnswer(long cardId, String uci, boolean right, Instant at, int box, LocalDate due);

    /** How many of the player's cards were introduced on that day. */
    int introducedOn(String username, LocalDate day);

    /** Puts up to {@code count} of the player's new cards, most costly first, in box 1 due that day. */
    int introduce(String username, LocalDate day, int count);

    /** The player's cards due on or before that day, most costly first. */
    List<DueCard> due(String username, LocalDate day);
}
