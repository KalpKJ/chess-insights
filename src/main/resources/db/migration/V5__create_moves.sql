-- Every distinct move ever played from a position, stored once: the links
-- between positions. A move from a given position always leads to the same
-- next position, whichever game plays it, so it is a fact about the
-- position, not about the game.

CREATE TABLE moves (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_position_id  bigint NOT NULL REFERENCES positions (id),
    to_position_id    bigint NOT NULL REFERENCES positions (id),

    -- The move in UCI: from-square, to-square, and a promotion piece if
    -- any (g1f3, e7e8q). Unambiguous, so it identifies the move.
    uci               text NOT NULL CHECK (uci ~ '^[a-h][1-8][a-h][1-8][qrbn]?$'),

    -- The same move in SAN, the notation players read: Nf3, exd5, O-O, e8=Q+.
    san               text NOT NULL CHECK (san ~ '^(O-O(-O)?|[KQRBN][a-h]?[1-8]?x?[a-h][1-8]|([a-h]x)?[a-h][1-8](=[QRBN])?)[+#]?$'),

    -- Each move from a position is stored once.
    CONSTRAINT one_row_per_move UNIQUE (from_position_id, uci),

    -- Every move changes the position, if only whose turn it is.
    CONSTRAINT move_changes_position CHECK (from_position_id <> to_position_id)
);
