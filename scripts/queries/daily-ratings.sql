-- Each day's closing rating per time control (#21). Same SQL as
-- JdbcRatingsRepository.DAILY, with the time zone and the first imported
-- player written in, so no username is in the repository.
WITH mine AS (
    SELECT pg.game_id, pg.time_class, pg.rating, pg.ended_at,
           (pg.ended_at AT TIME ZONE 'America/Winnipeg')::date AS day
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
)
, numbered AS (
    SELECT time_class, day, rating,
           ROW_NUMBER() OVER (PARTITION BY time_class, day
                              ORDER BY ended_at DESC, game_id DESC) AS nth
    FROM mine
)
SELECT time_class, day, rating
FROM numbered
WHERE nth = 1
ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], time_class), day;
