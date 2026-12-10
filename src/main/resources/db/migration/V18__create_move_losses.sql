-- #29: how much each analysed move gives up against the engine's best move
-- in the same position, in centipawns (0 for the best move itself). Worked
-- out when read, so it's always in step with analysed_moves (V17).

-- A move's evaluation as one number. A mate counts as 100000 centipawns less
-- the moves it takes (negative when being mated), as Evaluation.asCentipawns
-- does in Java: a mate beats any score, and a quicker mate a slower one.
-- A one-line SQL function that's IMMUTABLE is copied into the query that
-- calls it ("inlined"), so it costs nothing.
CREATE FUNCTION move_score(centipawns integer, mate integer) RETURNS integer
LANGUAGE sql IMMUTABLE
RETURN CASE WHEN mate > 0 THEN 100000 - mate
            WHEN mate < 0 THEN -100000 - mate
            ELSE centipawns
       END;

-- A plain join, not a WITH used twice: PostgreSQL would work a WITH out in
-- full first, and then compare every leak with every analysed move. As a
-- join, a query for one position and move reads two rows by their keys
-- (V17's primary key and one_move_per_rank).
CREATE VIEW move_losses AS
SELECT m.position_id, m.uci,
       move_score(best.centipawns, best.mate) - move_score(m.centipawns, m.mate) AS loss
FROM analysed_moves m
JOIN analysed_moves best ON best.position_id = m.position_id AND best.rank = 1;
