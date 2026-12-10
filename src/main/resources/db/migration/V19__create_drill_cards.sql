-- #29: a card to practise, for a leak where the player's usual move is a
-- mistake by the engine's measure. Kept by player, colour and position, not
-- by leak: a re-import works the leaks out again, and a card must outlive
-- that, and outlive its leak going away, so its history (#30) is kept.

CREATE TABLE drill_cards (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Deleting a player or a position deletes their cards; re-importing
    -- games deletes neither.
    player_id   bigint NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    color       text NOT NULL CHECK (color IN ('white', 'black')),
    position_id bigint NOT NULL REFERENCES positions (id) ON DELETE CASCADE,
    created_at  timestamptz NOT NULL,
    CONSTRAINT one_card_per_leak UNIQUE (player_id, color, position_id)
);

-- Statistics for the planner (CONTRIBUTING.md): the table starts empty, and
-- autovacuum keeps them current as cards arrive.
ANALYZE drill_cards;
