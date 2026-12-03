-- Walks a list of moves (UCI) from the starting position to the position
-- they reach (#22). Same SQL as JdbcOpeningTreeRepository.LINE, with three
-- moves written in. One row per step; fewer rows than moves + 1 means a move
-- was never played from where the walk had got to.
WITH RECURSIVE walk (step, position_id, san, uci) AS (
    SELECT 0, p.id, NULL::text, NULL::text
    FROM positions p
    WHERE p.fen = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -'
  UNION ALL
    SELECT w.step + 1, m.to_position_id, m.san, m.uci
    FROM walk w
    JOIN moves m ON m.from_position_id = w.position_id
                AND m.uci = (ARRAY['e2e4', 'e7e5', 'g1f3'])[w.step + 1]
)
SELECT w.step, w.san, w.uci, p.fen, o.name AS opening
FROM walk w
JOIN positions p     ON p.id = w.position_id
LEFT JOIN openings o ON o.id = p.opening_id
ORDER BY w.step;
