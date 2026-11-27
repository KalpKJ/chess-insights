-- Chess.com players: the person importing their games, and every opponent.

CREATE TABLE players (
    -- Our own key. GENERATED ALWAYS means PostgreSQL picks it; nobody can
    -- insert their own value by accident.
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Chess.com's permanent ID for the player. Usernames can change, so this
    -- is what identifies a player, and it can appear only once.
    chess_com_uuid uuid NOT NULL UNIQUE,

    -- The name as Chess.com shows it, e.g. "Hikaru". Only a label.
    username       text NOT NULL
);
