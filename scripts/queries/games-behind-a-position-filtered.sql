-- The games page after 1.e4 as Black, filtered to blitz during 2025 (#27).
WITH reached AS (
    SELECT DISTINCT gm.game_id
    FROM moves m
    JOIN game_moves gm ON gm.move_id = m.id
    WHERE m.to_position_id = (SELECT id FROM positions
                              WHERE fen = 'rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -')
)
SELECT g.url, pg.ended_at, pg.time_class, opp.username AS opponent,
       pg.opponent_rating, pg.outcome,
       count(*) OVER () AS total
FROM reached r
JOIN player_games pg     ON pg.game_id = r.game_id
JOIN imported_players ip ON ip.player_id = pg.player_id
JOIN players p           ON p.id = pg.player_id
JOIN players opp         ON opp.id = pg.opponent_id
JOIN games g             ON g.id = pg.game_id
WHERE lower(p.username) = (SELECT lower(username) FROM players
                           WHERE id = (SELECT min(player_id) FROM imported_players))
  AND pg.color = 'black'
  AND (CAST('blitz' AS text) IS NULL OR pg.time_class = 'blitz')
  AND (CAST(NULL AS text) IS NULL OR pg.color = NULL)
  AND (CAST('2025-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at >= '2025-01-01T06:00Z')
  AND (CAST('2026-01-01T06:00Z' AS timestamptz) IS NULL OR pg.ended_at < '2026-01-01T06:00Z')
ORDER BY pg.ended_at DESC, pg.game_id DESC
LIMIT 100;
