-- Find the moves that lead INTO a position: walking the position graph
-- backwards, e.g. "which games reached this position?" (#22, #23).
--
-- PostgreSQL indexes a primary key and every UNIQUE constraint by itself,
-- but never a foreign key. moves.from_position_id is already covered: it's
-- the first column of the one_row_per_move UNIQUE index. to_position_id
-- isn't, so without this every such lookup reads the whole moves table.
-- Timings before and after: docs/performance.md.
CREATE INDEX moves_to_position_id ON moves (to_position_id);
