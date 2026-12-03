-- The games page (#23): a player's 100 newest games as Black that reached
-- the position after 1.e4, the busiest Black position there is. Same SQL as
-- JdbcGamesRepository, with the first imported player written in.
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
ORDER BY pg.ended_at DESC, pg.game_id DESC
LIMIT 100;
