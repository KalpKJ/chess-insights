-- Results by opening with every filter on (#27): blitz, as White, during
-- 2025 (Winnipeg days). Same SQL as JdbcOpeningResultsRepository, with the
-- first imported player and the filters' values written in.
WITH mine AS (
    SELECT pg.game_id, pg.color, pg.outcome
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
    AND (CAST('blitz' AS text) IS NULL OR pg.time_class = 'blitz')
    AND (CAST('white' AS text) IS NULL OR pg.color = 'white')
    AND (CAST('2025-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at >= '2025-01-01T06:00Z')
    AND (CAST('2026-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at < '2026-01-01T06:00Z')
)
, deepest AS (
    SELECT DISTINCT ON (gm.game_id) gm.game_id, o.name
    FROM positions p
    JOIN openings o    ON o.id = p.opening_id
    JOIN moves m       ON m.to_position_id = p.id
    JOIN game_moves gm ON gm.move_id = m.id
    WHERE p.opening_id IS NOT NULL
    ORDER BY gm.game_id, gm.ply DESC
)
SELECT name, color, count(*) AS games,
       count(*) FILTER (WHERE outcome = 'win')  AS wins,
       count(*) FILTER (WHERE outcome = 'draw') AS draws,
       count(*) FILTER (WHERE outcome = 'loss') AS losses
FROM mine JOIN deepest USING (game_id)
GROUP BY name, color
ORDER BY name, color DESC;
