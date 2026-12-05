package io.github.kalpkj.chessinsights.insights;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link RatingsRepository} with window functions over the player_games view. */
@Repository
class JdbcRatingsRepository implements RatingsRepository {

    // The player's games, each with the local day it ended on.
    // AT TIME ZONE turns a moment (timestamptz) into the clock time in that
    // zone; ::date keeps the day.
    private static final String MY_GAMES = """
            WITH mine AS (
                SELECT pg.game_id, pg.time_class, pg.rating, pg.ended_at,
                       (pg.ended_at AT TIME ZONE ?::text)::date AS day
                FROM player_games pg
                JOIN imported_players ip ON ip.player_id = pg.player_id
                JOIN players p           ON p.id = ip.player_id
                WHERE lower(p.username) = lower(?)
                %s
            )
            """.formatted(Filters.SQL);

    private static final String SPEED_ORDER = "array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], time_class)";

    // ROW_NUMBER() numbers the games within each (time control, day), latest
    // first. Unlike GROUP BY, a window function keeps every row and adds a
    // column to it; keeping number 1 keeps each day's last game.
    // game_id breaks a tie between two games ending in the same second.
    private static final String DAILY = MY_GAMES + """
            , numbered AS (
                SELECT time_class, day, rating,
                       ROW_NUMBER() OVER (PARTITION BY time_class, day
                                          ORDER BY ended_at DESC, game_id DESC) AS nth
                FROM mine
            )
            SELECT time_class, day, rating
            FROM numbered
            WHERE nth = 1
            ORDER BY %s, day
            """.formatted(SPEED_ORDER);

    // DISTINCT ON (time_class) keeps the first row of each time control in the
    // ORDER BY: the highest rating, and of equal ones the earliest.
    // It needs ORDER BY to start with time_class, so the speed order is
    // applied outside.
    private static final String BEST = MY_GAMES + """
            SELECT time_class, rating, day
            FROM (
                SELECT DISTINCT ON (time_class) time_class, rating, day
                FROM mine
                ORDER BY time_class, rating DESC, ended_at
            ) best
            ORDER BY %s
            """.formatted(SPEED_ORDER);

    private final JdbcTemplate jdbc;

    JdbcRatingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RatingPoint> dailyRatingsOf(String username, ZoneId zone, Filters filters) {
        return jdbc.query(DAILY, (row, n) -> new RatingPoint(
                row.getString("time_class"),
                row.getObject("day", LocalDate.class),
                row.getInt("rating")), args(username, zone, filters));
    }

    @Override
    public List<BestRating> bestRatingsOf(String username, ZoneId zone, Filters filters) {
        return jdbc.query(BEST, (row, n) -> new BestRating(
                row.getString("time_class"),
                row.getInt("rating"),
                row.getObject("day", LocalDate.class)), args(username, zone, filters));
    }

    // A rating is the player's, whichever colour they had, so colour never filters it.
    private static Object[] args(String username, ZoneId zone, Filters filters) {
        return Filters.join(zone.getId(), username, filters.withoutColour().sqlArgs(zone));
    }
}
