-- The opening tree's moves from the starting position, as White, filtered
-- to blitz during 2025 (#27). Colour comes from the page, so the colour
-- filter is off (NULL).
WITH mine AS (
    SELECT pg.game_id, pg.outcome
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
      AND pg.color = 'white'
      AND (CAST('blitz' AS text) IS NULL OR pg.time_class = 'blitz')
      AND (CAST(NULL AS text) IS NULL OR pg.color = NULL)
      AND (CAST('2025-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at >= '2025-01-01T06:00Z')
      AND (CAST('2026-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at < '2026-01-01T06:00Z')
)
SELECT m.san,
       m.uci,
       count(DISTINCT mine.game_id)                                      AS games,
       count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'win')  AS wins,
       count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'draw') AS draws,
       count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'loss') AS losses
FROM moves m
JOIN game_moves gm ON gm.move_id = m.id
JOIN mine          ON mine.game_id = gm.game_id
WHERE m.from_position_id = (SELECT id FROM positions
                            WHERE fen = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -')
GROUP BY m.id, m.san, m.uci
ORDER BY games DESC, m.san;
