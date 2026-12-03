-- The players whose games were imported: "me", as opposed to the opponents
-- who are in the players table only because they played me (#54).
--
-- One row per imported player. player_id is both the primary key and a
-- foreign key: at most one row per player, and only for a stored player.
CREATE TABLE imported_players (
    player_id         bigint      PRIMARY KEY REFERENCES players (id) ON DELETE CASCADE,
    first_imported_at timestamptz NOT NULL,
    last_imported_at  timestamptz NOT NULL,
    CONSTRAINT last_import_not_before_first CHECK (last_imported_at >= first_imported_at)
);
