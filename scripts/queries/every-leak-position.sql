-- Every imported player's leak positions with the usual move (#80) and,
-- once analysed, what it loses (#29), for the engine analysis and the cards. Same SQL as JdbcLeaksRepository.EVERY_LEAK, with 5 games
-- written in.
WITH overall AS (
    SELECT pg.player_id, pg.color,
           avg(CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END) AS score
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    GROUP BY pg.player_id, pg.color
)
, leaks AS (
    SELECT pr.player_id, pr.color, pr.position_id,
           pr.games * o.score - pr.points AS cost
    FROM position_results pr
    JOIN overall o ON o.player_id = pr.player_id AND o.color = pr.color
    WHERE pr.time_class = 'any'
      AND pr.games >= 5
      AND pr.points < pr.games * o.score
)
SELECT l.player_id, l.color, l.position_id, p.fen, usual.uci AS usual_uci, ml.loss AS usual_loss
FROM leaks l
JOIN positions p ON p.id = l.position_id
LEFT JOIN LATERAL (
    SELECT m.uci
    FROM moves m
    JOIN game_moves gm   ON gm.move_id = m.id
    JOIN player_games pg ON pg.game_id = gm.game_id
    WHERE m.from_position_id = l.position_id
      AND pg.player_id = l.player_id
      AND pg.color = l.color
    GROUP BY m.id, m.san, m.uci
    ORDER BY count(DISTINCT gm.game_id) DESC, m.san
    LIMIT 1
) usual ON true
LEFT JOIN move_losses ml ON ml.position_id = l.position_id AND ml.uci = usual.uci
ORDER BY l.cost DESC, l.position_id
;
