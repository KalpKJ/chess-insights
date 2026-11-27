-- One row per finished game of standard chess, with both players in it.

CREATE TABLE games (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Chess.com's IDs for the game. Either one stops a game being stored
    -- twice when the same month is imported again.
    chess_com_uuid   uuid NOT NULL UNIQUE,
    url              text NOT NULL UNIQUE,

    -- Both players, as columns: NOT NULL means every game has exactly one
    -- white and one black player.
    white_player_id  bigint NOT NULL REFERENCES players (id),
    black_player_id  bigint NOT NULL REFERENCES players (id),
    white_rating     integer NOT NULL CHECK (white_rating >= 0),
    black_rating     integer NOT NULL CHECK (black_rating >= 0),

    -- The result in PGN notation: white won, black won, or a draw.
    result           text NOT NULL CHECK (result IN ('1-0', '0-1', '1/2-1/2')),

    -- How it ended.
    ended_by         text NOT NULL CHECK (ended_by IN (
                         'checkmate', 'resignation', 'timeout', 'abandonment',
                         'agreement', 'repetition', 'stalemate', 'insufficient_material',
                         'fifty_move_rule', 'timeout_vs_insufficient_material')),

    time_class       text NOT NULL CHECK (time_class IN ('bullet', 'blitz', 'rapid', 'daily')),
    -- As Chess.com writes it: "180+2" is 3 minutes plus 2 seconds a move,
    -- "1/86400" is one day a move.
    time_control     text NOT NULL,
    rated            boolean NOT NULL,
    ended_at         timestamptz NOT NULL,

    -- The whole game as PGN text. Positions are worked out from it later.
    pgn              text NOT NULL,

    -- Nobody plays themselves.
    CONSTRAINT different_players CHECK (white_player_id <> black_player_id),

    -- A decisive game ends in a decisive way, and a draw in a drawn way.
    CONSTRAINT result_matches_ending CHECK (
        (result IN ('1-0', '0-1')
            AND ended_by IN ('checkmate', 'resignation', 'timeout', 'abandonment'))
        OR (result = '1/2-1/2'
            AND ended_by IN ('agreement', 'repetition', 'stalemate', 'insufficient_material',
                             'fifty_move_rule', 'timeout_vs_insufficient_material'))
    )
);
