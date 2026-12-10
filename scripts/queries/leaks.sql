-- A player's 20 most costly leaks (#23), no filters: the 'any' rows of
-- position_results (V16). Same SQL as JdbcLeaksRepository, with the first
-- imported player, 5 games and 20 rows written in.
WITH me AS (
    SELECT ip.player_id
    FROM imported_players ip
    JOIN players p ON p.id = ip.player_id
    WHERE lower(p.username) = lower((SELECT username FROM players WHERE id = (SELECT min(player_id) FROM imported_players)))
)
, overall AS (
    SELECT pg.color,
           avg(CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS score
    FROM player_games pg
    WHERE pg.player_id = (SELECT player_id FROM me)
    AND (CAST(NULL AS text) IS NULL OR pg.time_class = NULL)
  AND (CAST(NULL AS text) IS NULL OR pg.color = NULL)
  AND (CAST(NULL AS timestamptz) IS NULL OR pg.ended_at >= NULL)
  AND (CAST(NULL AS timestamptz) IS NULL OR pg.ended_at < NULL)
    GROUP BY pg.color
)
, leaks AS (
    SELECT pr.color, pr.position_id, pr.games, pr.points, o.score AS overall,
           pr.games * o.score - pr.points AS cost,
           count(*) OVER () AS total
    FROM position_results pr
    JOIN overall o ON o.color = pr.color
    WHERE pr.player_id = (SELECT player_id FROM me)
      AND pr.time_class = COALESCE(CAST(NULL AS text), 'any')
      AND (CAST(NULL AS text) IS NULL OR pr.color = NULL)
      AND pr.games >= 5
      AND pr.points < pr.games * o.score
    ORDER BY cost DESC, pr.position_id
    LIMIT 20
)
SELECT l.color, l.position_id, l.games, l.points, l.overall, l.total,
       p.fen, op.name AS opening,
       line.sans, line.ucis,
       usual.san AS usual_san, usual.uci AS usual_uci, usual.games AS usual_games,
       ml.loss AS usual_loss
FROM leaks l
JOIN positions p      ON p.id = l.position_id
LEFT JOIN openings op ON op.id = p.opening_id
CROSS JOIN LATERAL (
    SELECT gm.game_id, gm.ply
    FROM moves m
    JOIN game_moves gm   ON gm.move_id = m.id
    JOIN player_games pg ON pg.game_id = gm.game_id
    WHERE m.to_position_id = l.position_id
      AND pg.player_id = (SELECT player_id FROM me)
      AND pg.color = l.color
      AND (CAST(NULL AS text) IS NULL OR pg.time_class = NULL)
    ORDER BY pg.ended_at DESC, gm.game_id DESC, gm.ply
    LIMIT 1
) reach
CROSS JOIN LATERAL (
    SELECT array_agg(m.san ORDER BY gm.ply) AS sans,
           array_agg(m.uci ORDER BY gm.ply) AS ucis
    FROM game_moves gm
    JOIN moves m ON m.id = gm.move_id
    WHERE gm.game_id = reach.game_id
      AND gm.ply <= reach.ply
) line
LEFT JOIN LATERAL (
    SELECT m.san, m.uci, count(DISTINCT gm.game_id) AS games
    FROM moves m
    JOIN game_moves gm   ON gm.move_id = m.id
    JOIN player_games pg ON pg.game_id = gm.game_id
    WHERE m.from_position_id = l.position_id
      AND pg.player_id = (SELECT player_id FROM me)
      AND pg.color = l.color
      AND (CAST(NULL AS text) IS NULL OR pg.time_class = NULL)
    GROUP BY m.id, m.san, m.uci
    ORDER BY games DESC, m.san
    LIMIT 1
) usual ON true
LEFT JOIN move_losses ml ON ml.position_id = l.position_id AND ml.uci = usual.uci
ORDER BY l.cost DESC, l.position_id;
