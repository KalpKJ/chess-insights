-- #30: when each card comes back (Leitner boxes), and every answer given.

-- cost: the leak's cost when the cards were last made (V19's CardMaker keeps
-- it current), so due cards can come most costly first.
-- box: 1 to 6, empty for a card not introduced yet (at most 10 new a day).
-- due_on: the local day it comes back; set exactly when box is.
ALTER TABLE drill_cards
    ADD COLUMN cost          numeric NOT NULL DEFAULT 0 CHECK (cost >= 0),
    ADD COLUMN box           smallint CHECK (box BETWEEN 1 AND 6),
    ADD COLUMN due_on        date,
    ADD COLUMN introduced_on date,
    ADD CONSTRAINT box_and_due_together CHECK ((box IS NULL) = (due_on IS NULL));

-- The due-today list: a player's cards by date.
CREATE INDEX drill_cards_due ON drill_cards (player_id, due_on);

-- One row per answer, right or wrong; the streak (#31) reads these.
CREATE TABLE drill_answers (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    card_id      bigint NOT NULL REFERENCES drill_cards (id) ON DELETE CASCADE,
    uci          text NOT NULL CHECK (uci ~ '^[a-h][1-8][a-h][1-8][qrbn]?$'),
    right_answer boolean NOT NULL,
    answered_at  timestamptz NOT NULL
);

CREATE INDEX drill_answers_by_card ON drill_answers (card_id, answered_at);

-- Statistics for the planner (CONTRIBUTING.md).
ANALYZE drill_cards;
ANALYZE drill_answers;
