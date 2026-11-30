-- Which move each game played at each turn: a game is a numbered list of
-- moves.

CREATE TABLE game_moves (
    -- Deleting a game deletes its list of moves. The shared positions and
    -- moves stay: other games may use them.
    game_id  bigint NOT NULL REFERENCES games (id) ON DELETE CASCADE,

    -- The half-move number: 1 is White's first move, 2 is Black's reply.
    ply      smallint NOT NULL CHECK (ply >= 1),

    move_id  bigint NOT NULL REFERENCES moves (id),

    -- One move per turn per game.
    PRIMARY KEY (game_id, ply)
);
