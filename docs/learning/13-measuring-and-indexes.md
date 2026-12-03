# Lesson 13: measuring queries, and indexes

Sprint 3 is about SQL that answers questions. Before writing any of it, this
step set up a way to **measure** queries, then used it to add the two
indexes the position graph was missing, with proof that they help and an
honest look at what they cost.

## Why measure first

"Add an index on every foreign key" sounds sensible, but each index has a
cost: disk space, and slower inserts, because every index has to be updated
on every insert. So the rule in #24 is: **no index without a timing that
justifies it.** That needs a reliable way to time a query.

## EXPLAIN and EXPLAIN ANALYZE

Put `EXPLAIN` in front of a query and PostgreSQL shows its **plan**: how it
intends to find the rows, without running it. `EXPLAIN ANALYZE` runs it for
real and adds what actually happened, including the time:

```sql
EXPLAIN ANALYZE
SELECT DISTINCT gm.game_id
FROM positions p
JOIN moves m       ON m.to_position_id = p.id
JOIN game_moves gm ON gm.move_id = m.id
WHERE p.fen = 'rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -';
```

The plan is a tree, read from the inside out. The parts that matter here are
the **scans**, the ways a table is read:

| Scan | Means |
|---|---|
| `Seq Scan on game_moves` | Read **every row** of the table, checking each |
| `Index Scan on moves using moves_to_position_id` | Look the rows up in an index, then fetch them from the table |
| `Index Only Scan on game_moves using game_moves_move_id` | The index alone has every column needed; the table isn't touched |

A `Seq Scan` isn't always bad: for a small table, reading it all is faster
than going through an index. On `game_moves`, with 185,702 rows, it is.

## The measuring script

Running `EXPLAIN ANALYZE` by hand once isn't a measurement: the first run
reads data from disk, and Windows might be busy during any one run. So
`scripts/measure.py` does it properly:

```
python scripts/measure.py scripts/queries/games-reaching-a-position.sql
```

```
games-reaching-a-position.sql: median 3.10 ms (fastest 2.61, slowest 5.60, 7 runs, chess_insights)
    Index Scan on positions using positions_fen_key
    Index Scan on moves using moves_to_position_id
    Index Scan on game_moves using game_moves_move_id
```

- One **warm-up** run that isn't counted.
- Seven timed runs, and the **median**: sort the times, take the middle one.
  Unlike the average, one 1,458 ms outlier (it really happened, before the
  indexes) can't drag it up.
- Every table access, so you can see *why* it's fast or slow.

It's written in Python because it drives `psql`, PostgreSQL's command-line
tool, and reads the password from `local.properties` just like the app does.
You don't need to read the Python: run it, and read its output.

## What an index is

An index is a **sorted copy of one or more columns**, each entry pointing to
its row, kept in a tree (a **B-tree**) so a value can be found in a few
steps instead of by reading everything. It's the index at the back of a
book: to find "transposition", you don't read every page.

```sql
CREATE INDEX moves_to_position_id ON moves (to_position_id);
```

### The first-column rule

An index on `(a, b)` is sorted by `a`, then by `b` within each `a`. So it
can find rows by `a`, or by `a` and `b`, but **not by `b` alone**, just as a
phone book sorted by surname then first name can't find everyone called
"Kalp".

That rule explained two things:

- `moves.from_position_id` already had an index, without anyone writing
  one: the `UNIQUE (from_position_id, uci)` constraint creates an index, and
  `from_position_id` is its first column. Sprint 2's notes had this wrong.
- `game_moves` has a primary key on `(game_id, ply)`. That finds a game's
  moves, but it can't find a **move's games**, since `move_id` isn't its
  first column.

### PostgreSQL doesn't index foreign keys

Primary keys and `UNIQUE` constraints get an index automatically, because
PostgreSQL needs one to enforce them. Foreign keys don't, because the
*referenced* side (a primary key) already has one. The referencing column,
like `moves.to_position_id`, is only indexed if you say so.

## The test

```java
@ParameterizedTest(name = "{0}.{1}")
@CsvSource({
        "moves,      from_position_id",
        "moves,      to_position_id",
        "game_moves, move_id",
        "game_moves, game_id",
})
void canFindRowsByEachColumnTheGraphIsWalkedBy(String table, String column) {
    Integer indexes = jdbc.queryForObject(INDEXES_LED_BY, Integer.class, table, column);
    assertThat(indexes).isPositive();
}
```

`INDEXES_LED_BY` asks PostgreSQL's own **catalog** (tables that describe the
database: `pg_index`, `pg_class`, `pg_attribute`) how many indexes have that
column first. Before the migrations, exactly the two missing ones failed and
the two already covered passed, which also proved the test can tell them
apart.

The test doesn't check speed (timings vary between machines, and CI's
database is empty). It guards the **decision**: if someone later drops one
of these indexes, a test fails and points to `docs/performance.md`.

## The results

| Query | Before | After |
|---|---|---|
| Games reaching a position | 78 ms, whole `moves` and `game_moves` read | 3.1 ms |
| Moves from a position | 75 ms, whole `game_moves` read | 2.5 ms |
| A player's results | 7 ms, whole `games` read | 9 ms: no index added; 3,130 rows are cheap to read |

Two lines of SQL, 25 to 30 times faster. And the cost, measured on the
583-game sample month imported into an empty test database:

| | Per game |
|---|---|
| Before | 54 ms |
| After | 64 ms |

Saving got about 10 ms slower per game. Your 3,130 games would take about
30 seconds longer to import. You import rarely and read constantly, so
that's a good trade, and now it's a **measured** one rather than a guess.

Both migrations also ran on your real database when the app next started:
V10 took 232 ms and V11 182 ms to build their indexes.

## How it was built

| Commit | Step |
|---|---|
| `chore: add a script that times queries with EXPLAIN ANALYZE` | The measuring tool and three queries |
| `test: expect every column the position graph is walked by to lead an index` | Red: 2 of 4 fail |
| `perf: index moves by the position they lead to` | V10 |
| `perf: index game moves by move` | V11: green, 150 tests |
| `docs: record how queries are measured and why each index exists` | `docs/performance.md` |

`perf:` is the Conventional Commits type for a change that makes something
faster without changing what it does.

## Your turn

Run `python scripts/measure.py scripts/queries/a-players-results.sql` and
read the plan: it's a `Seq Scan on games`. Would an index on
`games.white_player_id` help? Try it safely in `psql`, inside a transaction
you then undo, so nothing is kept:

```sql
BEGIN;
CREATE INDEX try_white ON games (white_player_id);
EXPLAIN ANALYZE SELECT count(*) FROM games WHERE white_player_id = 1;
ROLLBACK;
```

Does PostgreSQL use the index? Try again with the id of the player with the
most games. Why might it choose to read the whole table anyway?
