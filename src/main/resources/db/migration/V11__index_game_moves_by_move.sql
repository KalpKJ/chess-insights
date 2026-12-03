-- Find the games that played a move: the last step from a position to its
-- games, and the "how often" in the opening tree (#22, #23).
--
-- game_moves' primary key is (game_id, ply), which finds a game's moves but
-- can't find a move's games: an index is only usable from its first column.
-- Timings before and after: docs/performance.md.
CREATE INDEX game_moves_move_id ON game_moves (move_id);
