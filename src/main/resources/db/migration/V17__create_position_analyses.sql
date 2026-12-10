-- #80: what a chess engine said about a position, saved so it's worked out
-- once. One row per analysed position, and one per move it judged.

CREATE TABLE position_analyses (
    -- Deleting a position deletes its analysis (and, below, its moves).
    position_id bigint PRIMARY KEY REFERENCES positions (id) ON DELETE CASCADE,
    engine      text NOT NULL CHECK (engine <> ''),     -- its name and version, e.g. 'Stockfish 19'
    depth       smallint NOT NULL CHECK (depth > 0),    -- half-moves searched ahead
    analysed_at timestamptz NOT NULL
);

CREATE TABLE analysed_moves (
    position_id bigint NOT NULL REFERENCES position_analyses (position_id) ON DELETE CASCADE,
    -- The same two notations as the moves table (V5). A best move may never
    -- have been played, so this doesn't point to moves.
    uci         text NOT NULL CHECK (uci ~ '^[a-h][1-8][a-h][1-8][qrbn]?$'),
    san         text NOT NULL CHECK (san ~ '^(O-O(-O)?|[KQRBN][a-h]?[1-8]?x?[a-h][1-8]|([a-h]x)?[a-h][1-8](=[QRBN])?)[+#]?$'),
    -- 1 to 3: the engine's first to third choice. Empty: a move evaluated on
    -- its own (a player's usual move that isn't among the best).
    rank        smallint CHECK (rank BETWEEN 1 AND 3),
    -- From the side to move's point of view: centipawns, or mate in N
    -- (negative: being mated). Exactly one of the two.
    centipawns  integer,
    mate        integer CHECK (mate <> 0),
    CONSTRAINT centipawns_or_mate CHECK ((centipawns IS NULL) <> (mate IS NULL)),
    PRIMARY KEY (position_id, uci),
    CONSTRAINT one_move_per_rank UNIQUE (position_id, rank)
);

-- Statistics for the planner (CONTRIBUTING.md). The tables start empty, so
-- this records just that; autovacuum keeps them current as rows arrive.
ANALYZE position_analyses;
ANALYZE analysed_moves;
