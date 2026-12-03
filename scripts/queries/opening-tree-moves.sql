-- The moves played from one position in a player's games with one colour
-- (#22): the starting position, the first imported player, as White. Same
-- SQL as JdbcOpeningTreeRepository.MOVES.
WITH mine AS (
    SELECT pg.game_id, pg.outcome
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
      AND pg.color = 'white'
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
