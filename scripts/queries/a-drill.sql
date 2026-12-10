-- One card's page (#29): the same SQL as drills-of-a-player.sql, for the
-- player's oldest card.
SELECT c.id, c.color, c.position_id, p.fen, op.name AS opening,
       line.sans, line.ucis,
       usual.san AS usual_san, usual.uci AS usual_uci, usual.games AS usual_games,
       usual.points AS usual_points
FROM drill_cards c
JOIN players pl       ON pl.id = c.player_id
JOIN positions p      ON p.id = c.position_id
LEFT JOIN openings op ON op.id = p.opening_id
LEFT JOIN LATERAL (
    SELECT gm.game_id, gm.ply
    FROM moves m
    JOIN game_moves gm   ON gm.move_id = m.id
    JOIN player_games pg ON pg.game_id = gm.game_id
    WHERE m.to_position_id = c.position_id
      AND pg.player_id = c.player_id
      AND pg.color = c.color
    ORDER BY pg.ended_at DESC, gm.game_id DESC, gm.ply
    LIMIT 1
) reach ON true
LEFT JOIN LATERAL (
    SELECT array_agg(m.san ORDER BY gm.ply) AS sans,
           array_agg(m.uci ORDER BY gm.ply) AS ucis
    FROM game_moves gm
    JOIN moves m ON m.id = gm.move_id
    WHERE gm.game_id = reach.game_id
      AND gm.ply <= reach.ply
) line ON true
LEFT JOIN LATERAL (
    SELECT m.san, m.uci, count(*) AS games,
           sum(CASE played.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS points
    FROM (
        SELECT DISTINCT m.id AS move_id, gm.game_id, pg.outcome
        FROM moves m
        JOIN game_moves gm   ON gm.move_id = m.id
        JOIN player_games pg ON pg.game_id = gm.game_id
        WHERE m.from_position_id = c.position_id
          AND pg.player_id = c.player_id
          AND pg.color = c.color
    ) played
    JOIN moves m ON m.id = played.move_id
    GROUP BY m.id, m.san, m.uci
    ORDER BY games DESC, m.san
    LIMIT 1
) usual ON true
WHERE pl.id = (SELECT min(player_id) FROM imported_players)
  AND c.id = (SELECT min(id) FROM drill_cards)
ORDER BY c.created_at, c.id;
