-- #29: how much each analysed move gives up against the engine's best move
-- in the same position, in centipawns (0 for the best move itself). Worked
-- out when read, so it's always in step with analysed_moves (V17).
--
-- A mate counts as 100000 centipawns less the moves it takes (negative when
-- being mated), as Evaluation.asCentipawns does in Java: a mate beats any
-- score, and a quicker mate beats a slower one.

CREATE VIEW move_losses AS
WITH scored AS (
    SELECT position_id, uci, rank,
           CASE WHEN mate > 0 THEN 100000 - mate
                WHEN mate < 0 THEN -100000 - mate
                ELSE centipawns
           END AS score
    FROM analysed_moves
)
SELECT s.position_id, s.uci, best.score - s.score AS loss
FROM scored s
JOIN scored best ON best.position_id = s.position_id AND best.rank = 1;
