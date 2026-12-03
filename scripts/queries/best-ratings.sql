-- The best rating per time control and the first day it was reached (#21).
-- Same SQL as JdbcRatingsRepository.BEST.
WITH mine AS (
    SELECT pg.game_id, pg.time_class, pg.rating, pg.ended_at,
           (pg.ended_at AT TIME ZONE 'America/Winnipeg')::date AS day
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
)
SELECT time_class, rating, day
FROM (
    SELECT DISTINCT ON (time_class) time_class, rating, day
    FROM mine
    ORDER BY time_class, rating DESC, ended_at
) best
ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], time_class);
