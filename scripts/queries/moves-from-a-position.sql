-- The moves played from the starting position, most played first.
-- One step of the opening tree (#22). Walks the graph forwards.
SELECT m.san, count(*) AS games
FROM positions p
JOIN moves m       ON m.from_position_id = p.id
JOIN game_moves gm ON gm.move_id = m.id
WHERE p.fen = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -'
GROUP BY m.san
ORDER BY games DESC;
