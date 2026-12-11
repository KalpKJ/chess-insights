package io.github.kalpkj.chessinsights.drills;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import io.github.kalpkj.chessinsights.insights.Practice;
import io.github.kalpkj.chessinsights.insights.Streak;

/**
 * When each drill card comes back (#30): Leitner boxes. A right answer moves
 * a card up a box, a miss sends it back to box 1; box 1 returns the next day,
 * then 2, 4, 8, 16 and 32 days. New cards arrive at most {@link #NEW_PER_DAY}
 * a day, most costly first. Days are local days, as on the rating chart.
 */
@Service
public class DrillScheduler implements Practice {

    public static final int NEW_PER_DAY = 10;
    static final int TOP_BOX = 6;

    private final ScheduleRepository schedule;
    private final Clock clock;
    private final ZoneId zone;

    @Autowired
    DrillScheduler(ScheduleRepository schedule, Clock clock) {
        this(schedule, clock, ZoneId.systemDefault());
    }

    DrillScheduler(ScheduleRepository schedule, Clock clock, ZoneId zone) {
        this.schedule = schedule;
        this.clock = clock;
        this.zone = zone;
    }

    /** Days until a card in this box comes back: 1, 2, 4, 8, 16, 32. */
    static int intervalDays(int box) {
        return 1 << (box - 1);
    }

    /** Saves an answer and moves the card to its next box and day. */
    void answer(long cardId, String uci, boolean right) {
        Integer box = schedule.box(cardId);
        int next = right ? Math.min((box == null ? 1 : box) + 1, TOP_BOX) : 1;
        schedule.saveAnswer(cardId, uci, right, clock.instant(), next, today().plusDays(intervalDays(next)));
    }

    /** The cards due today, most costly first, after introducing today's new ones. */
    List<DueCard> dueToday(String username) {
        LocalDate today = today();
        int room = NEW_PER_DAY - schedule.introducedOn(username, today);
        if (room > 0) {
            schedule.introduce(username, today, room);
        }
        return schedule.due(username, today);
    }

    @Override
    public int countDueToday(String username) {
        return dueToday(username).size();
    }

    /** The practice streak up to today, in local days (#31). */
    @Override
    public Streak streak(String username) {
        return schedule.streak(username, today(), zone);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }
}
