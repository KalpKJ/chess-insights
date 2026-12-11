-- The first imported player's practice streak (#31): days in a row with an
-- answer, current (reaching today or yesterday) and longest, in Chicago's
-- local days. Same SQL as JdbcScheduleRepository.STREAK, with the zone and
-- today written in.
WITH days AS (
    SELECT DISTINCT (a.answered_at AT TIME ZONE 'America/Chicago')::date AS day
    FROM drill_answers a
    JOIN drill_cards c ON c.id = a.card_id
    WHERE c.player_id = (SELECT min(player_id) FROM imported_players)
)
, islands AS (
    SELECT day, day - CAST(row_number() OVER (ORDER BY day) AS integer) AS island
    FROM days
)
, runs AS (
    SELECT max(day) AS last_day, count(*) AS length
    FROM islands
    GROUP BY island
)
SELECT COALESCE(max(length) FILTER (WHERE last_day >= current_date - 1), 0) AS current,
       COALESCE(max(length), 0) AS longest
FROM runs;
