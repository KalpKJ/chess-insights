# Lesson 6: opening names, reference data and domains

Positions now have names. Insert the position after 1.e4 c5 2.Nf3 d6 3.d4
cxd4 4.Nxd4 Nf6 5.Nc3 a6 and the database can tell you it's the
**Sicilian Defense: Najdorf Variation, B90**. In Sprint 3 that turns "your
results by position" into "your results in the Najdorf".

This lesson covers four ideas: using someone else's data responsibly,
reference data, joining on a natural key, and domains.

## 1. Using someone else's data

We didn't type 3,865 opening names. They come from the list Lichess
publishes at github.com/lichess-org/chess-openings. Before using any data
you didn't make, check three things:

1. **The licence: may we use it?** This list is public domain: "As a
   collection of facts, this data set is in the public domain," with any
   curation released under **CC0**, which lets anyone copy and use it for
   any purpose without asking. Data with no licence, or a licence that
   forbids reuse, would have been a dead end, however convenient.
2. **Its shape: what's actually in it?** Before designing the table, a
   short script checked every row (lesson summary below). Never design
   from the README alone.
3. **Its provenance: where exactly did this copy come from?**
   `data/openings/README.md` records the source repository, the exact CI
   run it was built by, the date, the row count and a **SHA-256 checksum**:
   a fingerprint of the file. Anyone can recompute it and prove the file
   wasn't changed.

What the check found, and how each finding shaped the table:

| Finding | Design decision |
|---|---|
| Every `epd` matches our FEN rule exactly | `fen` can use the same rule as `positions.fen` |
| Every position appears once | `fen` is `UNIQUE` |
| 308 names appear more than once (several move orders for one opening) | `name` is **not** unique |
| Every ECO code is a letter A–E plus two digits | `CHECK (eco ~ '^[A-E][0-9]{2}$')` |
| 1,063 names contain apostrophes; some have accents (Kádas) | The generator escapes `'` as `''`; the databases are UTF-8, so accents are safe |

## 2. Reference data

Most tables hold data that **users** create: their games, positions and
moves. `openings` is different: it's **reference data**, a fixed list
the app looks things up in, the same for everyone, like a dictionary. It
changes rarely, and only when we decide to update it.

That's why it's loaded by a **migration**, not by the app: every database
(yours, the test one, CI's, the future hosted one) gets exactly the same
list, at the same version, the same way it gets its tables. The tests can
even count on it: `loadsEveryOpeningInTheLichessList` checks all 3,865 rows
arrived.

The migration is 3,865 rows long, so it isn't written by hand. A small
script, `scripts/generate_openings_migration.py`, reads the TSV and writes
`V9__load_openings.sql`: 8 `INSERT` statements of up to 500 rows each.

```sql
INSERT INTO openings (eco, name, pgn, fen) VALUES
    ('A00', 'Amar Opening', '1. Nh3', 'rnbqkbnr/pppppppp/8/8/8/7N/PPPPPPPP/RNBQKB1R b KQkq -'),
    ...
```

In SQL, text goes in single quotes, so a name containing a single quote
needs it doubled: `'King''s Gambit'`. The script's `sql_text` function does
exactly that.

**Updating the list later:** replace the TSV and generate a *new* migration
(say `V12__reload_openings.sql`, which deletes and re-inserts). V9 is never
edited: it has already run.

### Keeping a file byte-for-byte

Git on Windows converts line endings in text files when you check them
out, which would change the TSV's bytes on your machine, and its checksum
would no longer match the README. The new `.gitattributes` file tells Git
to leave `.tsv` files under `data/` exactly as they are:

```
data/**/*.tsv -text
```

## 3. Joining on a natural key

You chose design **A**: `openings` isn't linked to `positions` by a foreign
key. They're matched by the FEN **text**, which is unique in both tables:

```sql
SELECT o.eco, o.name
FROM positions p
JOIN openings o ON o.fen = p.fen
WHERE p.id = ?;
```

`fen` is a **natural key**: it identifies a position in the real world,
not just in our database. (Our `id` columns are surrogate keys; lesson 4.)
Joining on it works because both tables write positions by exactly the
same rule.

Why not option B, putting every opening position into `positions` with a
foreign key? Because `positions` means "positions reached in your games".
Adding 3,865 positions you may never have played would change that meaning
and quietly distort statistics such as "how many different positions have
I reached?".

The join is an **inner join**, so a position without a name simply returns
no row: `findsNoNameForAPositionThatIsNotAnOpening` checks that. Most
positions in a game have no name; only the opening phase does.

### The transposition, named

Remember the transposition from lesson 5: 1.Nf3 d5 2.d4 and 1.d4 d5 2.Nf3
reach the same position. It's in the list as **Queen's Pawn Game:
Zukertort Variation, D02**. Because the name hangs on the *position*, not
on the moves, both games get the same name. That's
`namesThePositionWhicheverMoveOrderReachedIt`.

### What about a whole game's opening?

A game passes through many positions; several may have names
(1.e4 is "King's Pawn Game", later it's the "Sicilian Defense", later
still the "Najdorf"). The usual rule is: **a game's opening is the last
named position it passed through.** That's one query over `game_moves`,
`moves`, `positions` and `openings`, ordered by `ply` descending. It belongs
with the opening statistics in issue #20.

## 4. Domains: a rule written once

`openings.fen` needs exactly the same rule as `positions.fen`. Copying the
long regular expression would mean two copies that could drift apart. So
V7 creates a **domain**:

```sql
CREATE DOMAIN chess_fen AS text
    CHECK (VALUE ~ '^([pnbrqkPNBRQK1-8]{1,8}/){7}[pnbrqkPNBRQK1-8]{1,8} [wb] (-|[KQkq]{1,4}) (-|[a-h][36])$');
```

A domain is a named type: an existing type (`text`) plus rules. `VALUE`
stands for whatever is being stored. Any column declared as `chess_fen`
gets the rule automatically:

```sql
fen chess_fen NOT NULL UNIQUE
```

`positions.fen` already had the rule as a `CHECK` from V4, and V4 can't be
edited. So V7 also moves it over:

```sql
ALTER TABLE positions ALTER COLUMN fen TYPE chess_fen;
ALTER TABLE positions DROP CONSTRAINT positions_fen_check;
```

`positions_fen_check` is the name PostgreSQL gave the original CHECK
automatically (table, column, `check`). It was looked up in the database
first, rather than guessed.

This was committed as `refactor:`, not `feat:`: nothing a user can see
changed, and all 34 position tests, including the ones that feed in bad
FEN, still passed afterwards. They're the proof the refactor was safe.

## How it was built

| Commit | Step | Tests |
|---|---|---|
| `test: expect positions to be named from the Lichess opening list` | Red | 14 failing: `relation "openings" does not exist` |
| `refactor: move the FEN rule into a chess_fen domain` | Refactor first | the 34 position tests still green |
| `feat: add the openings table` | Green, part 1 | 8 of 14: the table's rules |
| `chore: add the Lichess opening list and a script to load it` | Data | |
| `feat: load the 3,865 Lichess openings` | Green, part 2 | 14 of 14 |
| `chore: keep the opening list byte-for-byte as published` | Tidy | |

69 tests in all now.

## Your turn

After merging, start the app once so Flyway runs V7 to V9, then in psql:

```sql
SELECT count(*) FROM openings;
SELECT eco, name FROM openings WHERE name LIKE 'Sicilian Defense: Najdorf%' ORDER BY eco;
SELECT eco, count(*) FROM openings GROUP BY eco ORDER BY count(*) DESC LIMIT 5;
\dD
```

The third query is a preview of Sprint 3: `GROUP BY` and `count(*)`,
answering "which ECO codes have the most named variations?". `\dD` lists
domains.
