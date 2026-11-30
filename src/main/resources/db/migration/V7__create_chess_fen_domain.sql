-- The rule for what a stored position looks like, written once.
--
-- positions has had this rule since V4; openings (V8) needs it too. A
-- DOMAIN is a named type with rules attached, so both tables can say
-- "fen chess_fen" instead of repeating the pattern. V4 can't be edited (it
-- has run), so this migration moves positions over to the domain.

-- FEN without the two move counters: piece placement (8 ranks), side to
-- move, castling rights, and an en passant square only when a capture there
-- is possible.
CREATE DOMAIN chess_fen AS text
    CHECK (VALUE ~ '^([pnbrqkPNBRQK1-8]{1,8}/){7}[pnbrqkPNBRQK1-8]{1,8} [wb] (-|[KQkq]{1,4}) (-|[a-h][36])$');

ALTER TABLE positions ALTER COLUMN fen TYPE chess_fen;

-- The same rule, now enforced by the domain.
ALTER TABLE positions DROP CONSTRAINT positions_fen_check;
