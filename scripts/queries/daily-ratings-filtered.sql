-- Each day's closing rating, filtered to blitz during 2025 (#27).
WITH mine AS (
    SELECT pg.game_id, pg.time_class, pg.rating, pg.ended_at,
           (pg.ended_at AT TIME ZONE 'America/Winnipeg')::date AS day
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
      AND (CAST('blitz' AS text) IS NULL OR pg.time_class = 'blitz')
      AND (CAST(NULL AS text) IS NULL OR pg.color = NULL)
      AND (CAST('2025-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at >= '2025-01-01T06:00Z')
      AND (CAST('2026-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at < '2026-01-01T06:00Z')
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
