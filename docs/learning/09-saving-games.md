# Lesson 9: saving a whole game, all or nothing

Lesson 8 turned a game's PGN into a list of moves. This lesson stores that
list, along with the game and its players, in the five tables from
lessons 4 and 5. It's where your database course meets real code: upserts,
transactions, arrays, and a performance investigation.

## What "saving a game" means

One game touches every table:

| Table | Rows for one 80-move game | Already there? |
|---|---|---|
| `players` | 2 | Often: you're in every game; opponents recur |
| `games` | 1 | Only if this game was imported before |
| `positions` | up to 81 | The opening positions almost always are |
| `moves` | up to 80 | 1.e4 is stored once, for every game that plays it |
| `game_moves` | 80 | Never: they're this game's own list |

Two requirements make this interesting:

1. **Reuse what's there.** Positions and moves are shared (lesson 5), so
   saving must find existing rows instead of failing on the `UNIQUE`
   constraints.
2. **All or nothing.** If anything goes wrong halfway (say, the moves fail a
   CHECK), there must be no half-stored game: no game row without its moves,
   no players for a game that isn't there.

## The interface and its input

```java
public interface GameRepository {
    /** @return true if saved; false if already stored, in which case nothing changes */
    boolean save(NewGame game);
}
```

`NewGame` is a game already in the **database's own terms**: the result as
`1-0`, the ending as `resignation`, the moves as `PlayedMove`s. Turning
Chess.com's codes (`"resigned"`, `"win"`) into these terms is the import
service's job (#43), not the repository's. Each class has one job
(single responsibility).

### A refactor first: no cycles between packages

`PlayedMove` was in the `importing` package (lesson 8). But the repository
lives in `games`, and the import service in `importing` will use the
repository. If `games` used `importing.PlayedMove` while `importing` used
`games.GameRepository`, each package would depend on the other: a **cycle**,
where neither can change or be understood alone. A move is a fact about a
game, so `PlayedMove` moved into `games`. Dependencies now run one way:
`importing → games`.

## Upserts: insert, or use what's there

### Players: insert or update

```sql
INSERT INTO players (chess_com_uuid, username)
VALUES (?, ?)
ON CONFLICT (chess_com_uuid) DO UPDATE SET username = EXCLUDED.username
RETURNING id
```

- **`ON CONFLICT (chess_com_uuid)`**: if a row with this uuid already exists
  (the UNIQUE constraint would be broken)...
- **`DO UPDATE SET username = EXCLUDED.username`**: ...update it instead.
  `EXCLUDED` means "the row you tried to insert". So a player who renamed
  themselves gets their new name.
- **`RETURNING id`**: give back the row's id, whether inserted or updated.
  No second query needed.

An insert-or-update is called an **upsert**.

### Games: insert, or report it's already there

```sql
INSERT INTO games (...) VALUES (...)
ON CONFLICT DO NOTHING
RETURNING id
```

`DO NOTHING` skips the row if it breaks a unique constraint (`chess_com_uuid`
or `url`). Then `RETURNING` returns **no rows**, and that's how the Java code
knows the game was already stored:

```java
if (gameIds.isEmpty()) {
    return false; // already stored: ON CONFLICT DO NOTHING inserted no row
}
```

## Arrays and unnest: many rows in one statement

The simple way to save 80 positions is 80 `INSERT` statements: 80 round
trips between Java and PostgreSQL, each with its own overhead. Instead, the
repository sends all the FEN strings as **one array**, and PostgreSQL's
`unnest` turns the array back into rows:

```sql
INSERT INTO positions (fen)
SELECT unnest(?::text[])
ON CONFLICT (fen) DO NOTHING
```

```java
String[] fenArray = fens.toArray(String[]::new);
jdbc.update(sql, (Object) fenArray);
```

- `?::text[]` says "this parameter is an array of text". The PostgreSQL
  driver sends a Java `String[]` as exactly that.
- `unnest(array)` returns one row per element. With several arrays,
  `unnest(a, b, c, d)` returns rows of `(a[1], b[1], c[1], d[1])`,
  `(a[2], b[2], ...)` and so on: parallel lists zipped into rows. That's how
  moves go in, four columns at once.
- `(Object) fenArray`: `jdbc.update` takes `Object... args`. A lone `String[]`
  would be mistaken for the whole argument list, so the cast says "this
  array is **one** argument".

Then the ids come back with one query each, so `game_moves` can point at
them:

```sql
SELECT id, fen FROM positions WHERE fen = ANY (?::text[])
```

`= ANY (array)` means "equal to any element", like `IN (...)` for an array.

Thinking in whole sets of rows instead of one row at a time is called
**set-based** SQL. Here it means about **seven statements per game**, whether
the game is 10 moves long or 200.

Inside one game, a move can repeat (a repetition: the same move from the
same position). Java removes duplicates first with a `LinkedHashMap` keyed by
`(from position, uci)`, the same key as the table's `UNIQUE` constraint. The
`record MoveKey` is that key in Java.

## Transactions: all or nothing

```java
@Override
@Transactional
public boolean save(NewGame game) {
```

A **transaction** is a group of statements that the database treats as one:
either all of them take effect (**commit**) or none of them do
(**rollback**). That's the **A** in ACID, atomicity, from your course.

`@Transactional` tells Spring: before this method runs, start a
transaction; if the method returns normally, commit; if it throws an
exception, roll back. Spring does it by wrapping the repository in a
**proxy**: an object that stands in front of it, starts the transaction,
calls the real method, then commits or rolls back. That's also why the method
must be called through the interface Spring hands out, not with `new`.

## The tests

`JdbcGameRepositoryTest`: 9 integration tests against the real test
database.

**Counting before and after.** Instead of "there are 4 positions", the tests
say "saving added 4 positions":

```java
Counts before = counts();
boolean saved = games.save(game(ALICE, BOB, "1. e4 e5 2. Nf3"));
assertThat(counts().minus(before)).isEqualTo(new Counts(2, 1, 4, 3, 3));
//                                    players, games, positions, moves, game_moves
```

So the tests don't depend on whatever else is in the database.

**Real moves.** The tests build their move lists with `TestMoves.of("1. e4 e5")`,
which uses the real PGN reader from lesson 8 (itself tested). No FEN strings
typed by hand, so no typos.

**Testing all-or-nothing** needs one trick. Every `@JdbcTest` test normally
runs inside a test transaction that's rolled back at the end, but then you
can't see what the repository *really* committed. So that one test switches
the test transaction off:

```java
@Test
@Transactional(propagation = Propagation.NOT_SUPPORTED)
void savesNothingAtAllIfAnyPartFails() {
```

It saves a game whose second move has the SAN `not-a-move` (the `moves`
table's CHECK refuses it), expects the exception, then checks that **neither
the game nor its players** exist. Since nothing is rolled back for it, a
`finally` block cleans up, just in case.

**Mutation check:** with `@Transactional` removed on purpose, exactly that
test failed (the players were committed before the moves failed). Put back,
all 9 pass.

## Trying it on real games

As with the PGN reader, the repository was tried outside the test suite on
the **587 real games**, saved into the test database with a rough version
of #43's Chess.com-to-our-terms mapping:

```
first pass: saved 583 games, skipped 4 (aborted/variants)
second pass (same games again): 583 recognised as already stored
rows: players=175, games=583, positions=45954, moves=46226, game_moves=50368
named positions reached: 408
most played first moves: [e4 344, d4 119, Nf3 51]
```

Sharing works: 50,368 game moves point at only 45,954 distinct positions and
46,226 distinct moves. Re-importing stores nothing new. And the openings
table (lesson 6) already names 408 of the positions reached.

### A performance investigation

It took about **55 seconds**: 0.1 s per game. Rather than guess why, it was
measured:

1. **First suspect: connections.** The check script opened a new database
   connection per game, and logging in to PostgreSQL is deliberately slow
   (password hashing). With a connection **pool** (as the app uses), it got
   faster, but not fast.
2. **Timing every statement** showed the three bulk inserts taking 22–34 ms
   each, while lookups took 3–5 ms.
3. **`EXPLAIN ANALYZE`** of one `game_moves` insert (109 rows) explained it:

```
Insert on game_moves (actual time=1.004..1.007)
Trigger for constraint game_moves_game_id_fkey: time=1.873 calls=109
Trigger for constraint game_moves_move_id_fkey: time=10.492 calls=109
Execution Time: 13.517 ms
```

The insert itself takes 1 ms; the **foreign-key checks** take 12. For every
row, PostgreSQL confirms the game and the move it points at really exist.
That's the price of integrity, paid per row. On this laptop it's an import
of about 3 minutes for 2,000 games, once. Worth it, so the foreign keys stay.
The numbers are recorded on issue #24, where performance work happens:
**measure first, then change**.

### And one more: the slow clean-up

Cleaning the test database with `DELETE FROM positions` crawled. For every
deleted position, PostgreSQL must check no move still points at it, and
`moves.from_position_id` / `to_position_id` have **no index**: PostgreSQL
indexes primary keys and UNIQUE columns automatically, but **not**
foreign-key columns. So each of 46,000 deletions scanned the whole `moves`
table. `TRUNCATE`, which empties whole tables at once instead of row by row,
finished instantly. That missing index is now the first candidate for #24.

## How it was built

| Commit | Step |
|---|---|
| `refactor: move PlayedMove into the games package` | No package cycle |
| `test: expect whole games to be saved once, all or nothing, sharing positions and moves` | Red |
| `feat: define the game repository and the games it saves` | The contract |
| `feat: save games with their players, positions and moves in one transaction` | Green: 9 of 9 |

99 tests in all now.

## Your turn

In psql, try an upsert by hand on the real database (then clean up):

```sql
INSERT INTO players (chess_com_uuid, username) VALUES ('11111111-1111-1111-1111-111111111111', 'first_name')
ON CONFLICT (chess_com_uuid) DO UPDATE SET username = EXCLUDED.username RETURNING id, username;

INSERT INTO players (chess_com_uuid, username) VALUES ('11111111-1111-1111-1111-111111111111', 'renamed')
ON CONFLICT (chess_com_uuid) DO UPDATE SET username = EXCLUDED.username RETURNING id, username;

SELECT unnest(ARRAY['a', 'b', 'c']);
SELECT * FROM unnest(ARRAY[1, 2], ARRAY['x', 'y']);

DELETE FROM players WHERE chess_com_uuid = '11111111-1111-1111-1111-111111111111';
```

Same id both times, new name the second time: that's an upsert.
