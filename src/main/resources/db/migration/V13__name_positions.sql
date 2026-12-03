-- Which opening names each position, stored on the position (#20).
--
-- "This position has a name" was only findable by matching positions.fen
-- against openings.fen: text against text, over every stored position
-- (159,800 and growing with each import). Results by opening needs only the
-- few hundred named ones. Storing the match as a number lets an index find
-- them directly.
--
-- It's the same fact twice (opening_id agrees with fen), so the database
-- keeps them in step itself, whichever table is written first: the two
-- triggers below. Nothing in the app has to remember.

ALTER TABLE positions
    ADD COLUMN opening_id bigint REFERENCES openings (id) ON DELETE SET NULL;

-- Name the positions already stored.
UPDATE positions p
SET opening_id = o.id
FROM openings o
WHERE o.fen = p.fen;

-- Only the named positions are indexed (a partial index): a few hundred
-- entries instead of one per position, and exactly the rows asked for by
-- WHERE opening_id IS NOT NULL.
CREATE INDEX named_positions ON positions (opening_id) WHERE opening_id IS NOT NULL;

-- A new position: look its name up as it's stored.
CREATE FUNCTION name_new_position() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.opening_id := (SELECT id FROM openings WHERE fen = NEW.fen);
    RETURN NEW;
END;
$$;

CREATE TRIGGER name_new_position
    BEFORE INSERT ON positions
    FOR EACH ROW EXECUTE FUNCTION name_new_position();

-- A new opening: name the position if it's already stored.
CREATE FUNCTION name_stored_position() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    UPDATE positions SET opening_id = NEW.id WHERE fen = NEW.fen;
    RETURN NEW;
END;
$$;

CREATE TRIGGER name_stored_position
    AFTER INSERT ON openings
    FOR EACH ROW EXECUTE FUNCTION name_stored_position();
