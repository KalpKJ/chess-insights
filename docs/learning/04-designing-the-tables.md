# Lesson 4: designing the players and games tables

This is the first lesson that is mostly your database course. The tables
are in `docs/database.md`, with the ER diagram. This lesson is about *why*
they look the way they do, because in an interview the "why" is what gets
asked.

## Start from real data

Before designing anything, we downloaded one month of real games from
Chess.com's public API (587 games) and looked at them. That changed the
design:

- Every player has a permanent `uuid`. **Usernames can be changed** on
  Chess.com, so a username can't be the key.
- Every game has a `uuid` and a `url`, both unique.
- Results come per player (`win`, `resigned`, `timeout`, `agreed`, ...), and
  also as one game result in the PGN (`1-0`, `0-1`, `1/2-1/2`).
- 8 of the 587 were `aborted`: cancelled before they really began. They
  aren't games worth analysing, so the import (sprint 2) will skip them and
  the table doesn't allow for them.

Designing from assumptions would have got at least two of those wrong.

## Keys: surrogate and natural

Each table has two kinds of key:

- `id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY` is a **surrogate
  key**: a number PostgreSQL makes up, with no meaning. Foreign keys point
  at it. It's small, fast to join on, and never changes.
- `chess_com_uuid uuid NOT NULL UNIQUE` is the **natural key**: how the real
  world identifies the thing. The `UNIQUE` constraint is what stops the same
  player or game being stored twice.

Why not make `chess_com_uuid` the primary key? It would work. But a 16-byte
UUID copied into every foreign key is bigger than an 8-byte number, and
keeping our own key means the database doesn't depend on Chess.com's ID
scheme. If Lichess games arrive later, they have different IDs, but our
`id` works the same for both.

`GENERATED ALWAYS` (rather than `BY DEFAULT`) means PostgreSQL refuses an
insert that tries to supply its own `id`. PoLA: nobody gets surprised by a
clash between a hand-picked id and a generated one.

## The big decision: two players in one row

Every game has a White and a Black player, each with a rating. You chose
between:

- **A:** columns `white_player_id`, `black_player_id`, `white_rating`,
  `black_rating` in `games`;
- **B:** a separate `game_sides` table with one row per colour.

We went with A, for integrity. With A, `NOT NULL` on both player columns
guarantees every game has exactly one White and one Black player. With B,
plain constraints can't say "exactly two rows per game": a bug in the import
could save a game with only one side, and nothing would stop it. (A trigger
could, but that's more code to get wrong. KISS.)

B's advantage is queries: "my games" is `WHERE player_id = ?`, while with A
you have to look in two columns. That's what the view is for.

## The view: player_games

```sql
SELECT g.id AS game_id, g.white_player_id AS player_id, 'white' AS color, ...
       CASE g.result WHEN '1-0' THEN 'win' WHEN '0-1' THEN 'loss' ELSE 'draw' END AS outcome
FROM games g
UNION ALL
SELECT g.id, g.black_player_id, 'black', ...
       CASE g.result WHEN '0-1' THEN 'win' WHEN '1-0' THEN 'loss' ELSE 'draw' END
FROM games g;
```

A **view** is a saved query that you can select from like a table. This one
shows every game twice: once from White's side and once from Black's, with
`outcome` from that player's point of view. Every insight query in sprint 3
starts from it:

```sql
SELECT outcome, count(*) FROM player_games WHERE player_id = 1 GROUP BY outcome;
```

`UNION ALL` stacks two result sets. Plain `UNION` would also remove
duplicate rows, which costs a sort and isn't needed here: the two halves can
never contain the same row, because `color` differs.

So the design gets A's integrity *and* B's convenient queries, and the
`CASE` that flips the result is written once instead of in every query
(DRY).

## Normalisation

Checking against the normal forms from your course:

- **1NF:** every column holds one value. `pgn` is one value (a document we
  store whole and never query inside with SQL); positions get their own
  table in #14.
- **2NF:** every table has a single-column primary key, so no column can
  depend on just part of the key.
- **3NF:** no column depends on another non-key column. The check: could any
  column be worked out from the others?
  - `outcome` (win/loss/draw) **can** be worked out from `result` and the
    colour. That's why it isn't stored: it lives in the view, computed when
    read. Storing it would mean two copies of one fact that could disagree.
  - `white_rating` is *not* a property of the player; it's the player's
    rating *in that game*. Ratings change every game, so they belong to
    `games`, not `players`.
  - `username` sits in `players`, not copied into `games`. A rename updates
    one row.

## Constraints: let the database say no

Every rule the data must follow is written into the table, not just the
Java code:

| Rule | Constraint |
|---|---|
| A game is stored once | `UNIQUE (chess_com_uuid)`, `UNIQUE (url)` |
| Both players exist | `REFERENCES players (id)` (foreign keys) |
| Both players are present | `NOT NULL` |
| Nobody plays themselves | `CHECK (white_player_id <> black_player_id)` |
| Ratings aren't negative | `CHECK (white_rating >= 0)` |
| Results are real results | `CHECK (result IN ('1-0', '0-1', '1/2-1/2'))` |
| The ending fits the result | `CHECK` across two columns: `result_matches_ending` |

Why in the database, when the import code could check all this? Because the
database is the last line of defence. Code has bugs, and later there may be
more code writing to these tables. A constraint holds for every insert, from
anywhere, forever.

The last one is the most interesting: a `CHECK` that looks at **two
columns** at once. A draw "ended by checkmate" is impossible in chess, so
the database refuses it.

`ended_by` uses our own words (`resignation`, `agreement`), not Chess.com's
codes (`resigned`, `agreed`). Translating happens once, in the import.
PoLA: the table reads like chess, not like one website's API.

## Text with CHECK, rather than PostgreSQL enums

`time_class text CHECK (time_class IN (...))` could also be written as a
PostgreSQL `ENUM` type. Enums are harder to change later (removing a value
means rebuilding the type), while a `CHECK` is replaced by a migration in
one line. For a handful of values that rarely change, `CHECK` is the simpler
tool. KISS again.

## What's not here, on purpose

- **No indexes** beyond the ones primary keys and `UNIQUE` create
  automatically. Notably, PostgreSQL does *not* index foreign keys on its
  own, so "all games of player 1" will scan the whole table. That's fine for
  now: in #24 we'll measure the slow queries with `EXPLAIN ANALYZE`, add
  indexes, and measure again. That before/after is a better lesson than
  guessing now.
- **Nothing for aborted games or variants** (Chess960, bughouse). The import
  skips them. YAGNI: no columns for data we never keep.

## How it was built: test-first

`GamesSchemaTest` has 14 tests, written before any table existed:

- **Red:** all 14 failed with `relation "players" does not exist`.
- **Green, step by step:**
  - `V1` (players): 2 passed.
  - `V2` (games and its constraints): 12 passed.
  - `V3` (the view): all 14 passed.

Each "refuses ..." test takes a valid game, changes **one** thing, and
expects the insert to fail:

```java
@Test
void refusesADrawEndedByCheckmate() {
    Map<String, Object> game = aGame(insertPlayer("a"), insertPlayer("b"));
    game.put("result", "1/2-1/2");
    game.put("ended_by", "checkmate");

    assertThatThrownBy(() -> insertGame(game)).isInstanceOf(DataIntegrityViolationException.class);
}
```

Because the starting game is valid (`storesAGameBetweenTwoPlayers` proves
it), the one change must be what the database refused. `aGame(...)` builds
that valid game in one place, so each test only states its one difference
(DRY, and the tests read like the rules they check).

## Your turn: try the constraints yourself

Start the app once so Flyway builds the tables in `chess_insights`, then in
psql:

```
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U chess_insights -d chess_insights
```

(The password is in `local.properties`.) Try:

```sql
SELECT * FROM flyway_schema_history;   -- V1, V2, V3 applied

INSERT INTO players (chess_com_uuid, username)
VALUES (gen_random_uuid(), 'me'), (gen_random_uuid(), 'them');

-- Now break a rule on purpose, and read the error:
INSERT INTO games (chess_com_uuid, url, white_player_id, black_player_id,
                   white_rating, black_rating, result, ended_by,
                   time_class, time_control, rated, ended_at, pgn)
VALUES (gen_random_uuid(), 'x', 1, 2, 1500, 1500, '1/2-1/2', 'checkmate',
        'blitz', '180', true, now(), '');
```

PostgreSQL answers with which constraint failed: `result_matches_ending`.
Fix the `ended_by` to `'agreement'`, run it again, then look at the game
through the view:

```sql
SELECT * FROM player_games;
```

Clean up afterwards, so the real database starts empty for the import:

```sql
DELETE FROM games; DELETE FROM players;
```
