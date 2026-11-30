-- Named chess openings: reference data, loaded from the Lichess opening
-- list in V9 (see data/openings/README.md for the source and licence).
--
-- An opening is a position with a name. Its fen uses the same format as
-- positions.fen, so a position's opening is found by matching the text:
--   SELECT o.name FROM positions p JOIN openings o ON o.fen = p.fen

CREATE TABLE openings (
    id    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- The Encyclopaedia of Chess Openings code: a letter A to E and two
    -- digits, e.g. B90. Several names can share a code, and one name can
    -- have several codes.
    eco   text NOT NULL CHECK (eco ~ '^[A-E][0-9]{2}$'),

    -- e.g. "Sicilian Defense: Najdorf Variation". Not unique: Lichess lists
    -- several move orders for some openings under the same name.
    name  text NOT NULL CHECK (name <> ''),

    -- The usual moves to reach it, as PGN: "1. e4 c5 2. Nf3 d6 ...".
    pgn   text NOT NULL,

    -- The position the opening names. Each position has one name.
    fen   chess_fen NOT NULL UNIQUE
);
