-- What Stockfish makes of a position: its best move and how good the
-- position is for the side to move. Kept per position, not per game, so a
-- position reached in many games (every opening) is evaluated once. A
-- game's review (#29 follow-up) judges each move by the evaluations of the
-- positions before and after it.

CREATE TABLE position_evaluations (
    position_id  bigint PRIMARY KEY REFERENCES positions (id) ON DELETE CASCADE,
    engine       text NOT NULL CHECK (engine <> ''),
    depth        smallint NOT NULL CHECK (depth > 0),
    -- Empty for a position with no moves: the game ended there (mate or
    -- stalemate). Otherwise the best move in both notations, and its score
    -- from the side to move's point of view: centipawns, or mate in N.
    best_uci     text CHECK (best_uci ~ '^[a-h][1-8][a-h][1-8][qrbn]?$'),
    best_san     text,
    centipawns   integer,
    mate         integer CHECK (mate <> 0),
    evaluated_at timestamptz NOT NULL,
    CONSTRAINT a_move_and_its_score CHECK (
        (best_uci IS NULL AND best_san IS NULL AND centipawns IS NULL AND mate IS NULL)
        OR (best_uci IS NOT NULL AND best_san IS NOT NULL AND (centipawns IS NULL) <> (mate IS NULL)))
);

-- Statistics for the planner (CONTRIBUTING.md); the table starts empty.
ANALYZE position_evaluations;
