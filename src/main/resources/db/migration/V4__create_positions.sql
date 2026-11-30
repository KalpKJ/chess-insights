-- Every distinct chess position reached in any imported game, stored once.

CREATE TABLE positions (
    id  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- The position in FEN, without its last two fields (the halfmove clock
    -- and the move number). Those only count moves; leaving them out means a
    -- position reached on move 5 and on move 9 has the same text, so it is
    -- stored once.
    --
    -- Four fields: piece placement (8 ranks), side to move, castling rights,
    -- en passant square. The import writes the en passant square only when a
    -- capture there is actually possible, for the same reason.
    fen text NOT NULL UNIQUE
        CHECK (fen ~ '^([pnbrqkPNBRQK1-8]{1,8}/){7}[pnbrqkPNBRQK1-8]{1,8} [wb] (-|[KQkq]{1,4}) (-|[a-h][36])$')
);
