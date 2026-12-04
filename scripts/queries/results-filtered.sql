-- Results by colour and time control with every filter on (#27): blitz,
-- as White, during 2025 (Winnipeg days). The filters are the four lines of
-- Filters.SQL with their values written in; off, each is NULL IS NULL.
SELECT pg.color,
       pg.time_class,
       count(*)                                  AS games,
       count(*) FILTER (WHERE pg.outcome = 'win')  AS wins,
       count(*) FILTER (WHERE pg.outcome = 'draw') AS draws,
       count(*) FILTER (WHERE pg.outcome = 'loss') AS losses
FROM player_games pg
JOIN imported_players ip ON ip.player_id = pg.player_id
JOIN players p           ON p.id = ip.player_id
WHERE lower(p.username) = (SELECT lower(username) FROM players
                           WHERE id = (SELECT min(player_id) FROM imported_players))
  AND (CAST('blitz' AS text) IS NULL OR pg.time_class = 'blitz')
  AND (CAST('white' AS text) IS NULL OR pg.color = 'white')
  AND (CAST('2025-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at >= '2025-01-01T06:00Z')
  AND (CAST('2026-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at < '2026-01-01T06:00Z')
GROUP BY pg.color, pg.time_class
ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], pg.time_class),
         pg.color DESC;
