-- Every game that reached the position after 1.e4 e5.
-- Needed by the opening tree (#22) and the leaks (#23): "show me the games".
-- Walks the graph backwards: position <- moves that lead to it <- games that played them.
SELECT DISTINCT gm.game_id
FROM positions p
JOIN moves m       ON m.to_position_id = p.id
JOIN game_moves gm ON gm.move_id = m.id
WHERE p.fen = 'rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -';
