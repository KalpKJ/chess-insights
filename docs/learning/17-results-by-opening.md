# Lesson 17: results by opening, and teaching the planner

#20 shows your results for each opening you've played, as White and as
Black. The SQL is short. Making it fast took most of the work, and it ended
in a lesson your database course may only touch on: the planner is only as
good as what it knows about your data.

## Which opening was this game?

Every position in a game might have a name: after 1.e4 it's the King's Pawn
Game, after 2.Nf3 the King's Knight Opening, after 3.Bb5 the Ruy Lopez. The
acceptance criteria say a game counts under the **deepest** named position
it reached, the last one before it left the book.

That's "the last row of each group" again, the same shape as lesson 16's
closing ratings. This time it uses `DISTINCT ON`:

```sql
SELECT DISTINCT ON (gm.game_id) gm.game_id, o.name
FROM ...
ORDER BY gm.game_id, gm.ply DESC
```

One row per game: the first in `ORDER BY`'s order, so the named position
with the highest ply (half-move number).

The rest is lesson 15's query, grouped by opening instead of time control:
one row per opening and colour, with `count(*) FILTER (WHERE ...)` for wins,
draws and losses.

On your data: 3,126 of 3,130 games have a named position. The other 4
ended before a move was played; they have no opening, so they're left out.

## First try: 281 ms

The budget is 100 ms. The first version took each of your games, every
move in it, and checked whether the position after it had a name:

```
your 3,130 games → 185,702 game_moves → moves → positions → openings?
```

Almost every one of those 185,702 lookups finds nothing: only 12,646 plies
reach a named position.

## Second try: walk the graph backwards

Lesson 13's indexes let a query walk the graph backwards: from a position to
the moves that reach it (`moves.to_position_id`, V10), and from a move to
the games that played it (`game_moves.move_id`, V11). So start from the
names:

```
openings → positions → moves into them → game_moves → games
```

That touches only the 12,646 plies that matter. Median: 78 ms. Under
budget, but each run gave a different time: 65 ms, then 490, then 211.

### Why the times jumped

The older results query ran at a steady 11 ms through the same tests, so
the machine wasn't the cause. The plan was. To match `openings.fen` with
`positions.fen` it read **all 159,800 positions**, and to read them faster
it started **parallel workers**: extra PostgreSQL processes, each reading
part of the table. Starting a process on Windows is slow and erratic. With
parallel workers turned off, just for the test, the query took a steady
50 ms.

That wasn't the fix, though. The real problem was reading every position to
find 372 named ones, and that read gets longer with every import.

## The fix: store the answer

"This position has a name" is a fact about the position. It was only
findable by comparing text. V13 stores it as a number on the position:

```sql
ALTER TABLE positions
    ADD COLUMN opening_id bigint REFERENCES openings (id) ON DELETE SET NULL;

UPDATE positions p SET opening_id = o.id FROM openings o WHERE o.fen = p.fen;

CREATE INDEX named_positions ON positions (opening_id) WHERE opening_id IS NOT NULL;
```

### A partial index

`WHERE opening_id IS NOT NULL` makes it a **partial index**: it holds only
the rows that pass the condition. That's 372 entries, not 159,800, and they
are exactly the rows the query asks for. A query can use it when its own
`WHERE` says the same thing, which is why the query writes
`WHERE p.opening_id IS NOT NULL` even though the join already implies it.

### The same fact twice, kept in step

`opening_id` repeats what `fen` already says. That's **denormalisation**:
storing a derived fact so reading is faster. The danger is the two
disagreeing, and here they could fall out of step in two ways:

1. A new position is saved by an import. Which opening is it?
2. A new opening is added (a test does this) after the position was saved.

Two **triggers** handle it in the database, so no Java code has to remember:

```sql
-- 1. A new position: look its name up as it's stored.
CREATE TRIGGER name_new_position
    BEFORE INSERT ON positions
    FOR EACH ROW EXECUTE FUNCTION name_new_position();

-- 2. A new opening: name the position if it's already stored.
CREATE TRIGGER name_stored_position
    AFTER INSERT ON openings
    FOR EACH ROW EXECUTE FUNCTION name_stored_position();
```

A `BEFORE INSERT` trigger can change the row before it's written
(`NEW.opening_id := ...`); an `AFTER INSERT` trigger runs once the row
exists. `NamedPositionsTest` checks both orders, and that the real Lichess
list names the position after 1.d4.

Nothing changed in `JdbcGameRepository`: its `INSERT INTO positions` now
fills in `opening_id` without knowing it.

## Third try: 270 ms?!

After V13 ran on your database, the query got *slower* than before, and
the plan read every table in full. Why ignore a perfect index?

PostgreSQL's **planner** chooses how to run a query from **statistics**
about each column: roughly how many rows there are, how many are null, and
the common values. `EXPLAIN` shows what it expected:

```
Index Only Scan using named_positions on positions  (rows=159001)
```

It expected 159,001 named positions, not 372, because `opening_id` was a
new column with **no statistics yet**. Believing that, reading whole tables
looked cheaper. After `ANALYZE positions` (which reads a sample of the table
and records the statistics):

```
Index Only Scan using named_positions on positions  (rows=437)
```

The guess was close, the plan used the index, and the query took 25 ms.

PostgreSQL refreshes statistics by itself (**autovacuum**), but only once
about 10% of a table's rows have changed. V13 changed 372 of 159,800, so
that wouldn't have happened for a long time.

### Why a V14, and not an edit to V13

V13 had already run on your database. Flyway stores a checksum of every
migration it has applied and refuses to start if one changes (the first
rule in the migrations README). So the fix is a migration of its own:

```sql
-- V14__analyze_positions.sql
ANALYZE positions;
```

Final time: **33 ms**, steady, with an index at every step. All four
versions returned the same 313 rows, checked with a checksum of the output.

### What it costs

The trigger does one lookup per new position. Importing the 583-game sample
month, alternating runs with the trigger on and off: 62 ms per game against
54 (medians), at most about 25 seconds more for your whole history. The
full table is in `docs/performance.md`.

## Hiding and sorting: in Java, not SQL

The issue's notes suggested `HAVING count(*) >= 5`. `HAVING` is `WHERE` for
groups: it runs after `GROUP BY`. But the page must also say **how many**
openings it hid, and a group removed by `HAVING` can't be counted. So the
query returns every group (313 rows, small), and `OpeningTable` decides:

```java
List<OpeningRow> shown = rows.stream()
        .filter(row -> row.games() >= MIN_GAMES)
        .sorted(sort.order())
        .toList();
```

That's also plain Java to unit test, including the boundary: an opening
with exactly 5 games is shown (`showsAnOpeningWithExactlyFiveGames`).

### Comparators that never tie

```java
GAMES(Comparator.comparingInt(OpeningRow::games).reversed()
        .thenComparing(Comparator.comparingDouble(OpeningRow::score).reversed())),
```

and every order ends `.thenComparing(OpeningRow::opening)`, A to Z. Without
a last tie-breaker, two rows with the same games and score could swap
places between visits, the same "answer depends on luck" bug as lesson 16.

### ?sort= in the address

`/players/{username}/openings?sort=score`. The controller takes it as a
plain `String` and `OpeningSort.from` reads it: `score` in any case means
score, and anything else (missing, misspelled) means games. A mistyped link
still shows the page instead of an error.

In the table, the column the rows are sorted by carries
`aria-sort="descending"`, so a screen reader announces it; the other column
heading is a link to sort by it.

## Mutation checks

| Broken on purpose | Tests that failed |
|---|---|
| `ORDER BY gm.game_id, gm.ply` (the *first* named position, not the deepest) | 3 query tests, including `namesAGameAfterTheDeepestNamedPositionItReached` |
| `row.games() > MIN_GAMES` (hides openings with exactly 5 games) | `showsAnOpeningWithExactlyFiveGames`, and a page test |

## On your data

99 rows shown; 214 openings with fewer than 5 games hidden (351 games).
The top row is the Pirc Defense as Black: 566 games, 49.9%.

## How it was built

| Commit | Step |
|---|---|
| `test: expect results by opening, named after the deepest named position` | Red: 23 new test cases |
| `refactor: write the chess score once, for every table of results` | `Score.of`, used by #19's rows too |
| `feat: count a player's results by the deepest named opening each game reached` | The query (78 ms) |
| `feat: hide openings played fewer than 5 times, and sort by games or score` | `OpeningTable`, `OpeningSort` |
| `feat: show a player's results by opening, with a count of what's hidden` | The page |
| `feat: link the results by opening from the player page` | Green: 224 tests |
| `test: expect each position to know which opening names it` | Red: 5 cases |
| `feat: store which opening names each position, kept in step by the database` | V13 |
| `perf: find the named positions through V13's index, not by matching FEN text` | Green: 229 tests |
| `perf: refresh the statistics on positions so the planner uses V13's index` | V14 |
| `docs: ...` | Database docs, timings, this lesson |

## Your turn

Sort your openings by score. The top rows are openings with exactly 5 games
and 80% or 100%: luck, mostly. A score from 5 games says much less than
one from 500. In `psql`, write a query over the same groups that keeps
only openings with at least 30 games (`HAVING`, this time), and find your
best and worst. Then think about how the page could show how sure a score
is, not just what it is.
