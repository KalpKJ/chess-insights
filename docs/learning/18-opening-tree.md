# Lesson 18: the opening tree, recursion in SQL

#22 lets you walk through your own games move by move: from the starting
position, which moves you played, how often and how they scored; click one,
and the same for the opponent's replies, and so on. It's the first page that
uses the position graph from lesson 5 the way it was designed to be used.

## Where are we? The address says

The acceptance criteria want the position in the address, so a page can be
bookmarked. There were two ways to write it:

| | Address | Trade-off |
|---|---|---|
| The position | `?fen=rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR%20w%20KQkq%20-` | Says where you are, but not how you got there |
| **The moves (chosen)** | `?color=white&moves=e2e4,e7e5` | Readable, and the page can show the path with a link back to each step |

The moves are in **UCI** (`e2e4`: from-square, to-square), not SAN (`e4`).
SAN uses `+`, `#` and `=`, and `+` in an address means a space. UCI only uses
letters and digits, which never need escaping, and a move's UCI is unique
from its position (the `one_row_per_move` constraint from lesson 5).

The address is something anyone can type, so the controller checks every
part against `[a-h][1-8][a-h][1-8][qrbn]?` before it reaches the database. A
part that isn't a move (`zz`, an empty part from `e2e4,,e7e5`) answers 404,
and the test checks the repository was never even asked. That's the same
"trust nothing from outside" rule as the username check on the import page.

## Walking a line: WITH RECURSIVE

From `e2e4,e7e5,g1f3`, the page needs the position they reach. Each move
depends on where the one before it led, so this is a **recursive query**:

```sql
WITH RECURSIVE walk (step, position_id, san, uci) AS (
    -- 1. Where it starts: the starting position, step 0.
    SELECT 0, p.id, NULL::text, NULL::text
    FROM positions p
    WHERE p.fen = ?
  UNION ALL
    -- 2. Repeated: from the last row, follow the next move in the array.
    SELECT w.step + 1, m.to_position_id, m.san, m.uci
    FROM walk w
    JOIN moves m ON m.from_position_id = w.position_id
                AND m.uci = (?::text[])[w.step + 1]
)
SELECT ... FROM walk ...
```

How PostgreSQL runs it:

1. Runs the first `SELECT` once: one row, step 0.
2. Runs the second `SELECT` with `walk` meaning **only the rows the last
   round produced**. For step 0 it looks for the move `array[1]` (`e2e4`)
   from the starting position: one row, step 1.
3. Repeats with that row, and the next, until a round produces **no rows**.

It stops in two ways, and both are needed:

- **The array runs out.** Arrays in SQL start at 1, and `array[4]` of a
  three-move array is `NULL`. `m.uci = NULL` is never true (it's *unknown*),
  so the round finds nothing.
- **A move wasn't played there.** Same thing: no row matches.

Java tells them apart by counting: three moves should give four rows (steps
0 to 3). Fewer means the walk stopped early, and the page answers 404:

```java
if (walk.size() != moves.size() + 1) {
    return Optional.empty();  // stopped early: a move wasn't found
}
```

Each round is one lookup in the `one_row_per_move` index, so a line of any
length takes about 0.3 ms.

Recursive queries are what SQL uses for anything shaped like a tree or a
graph: an organisation chart, folders inside folders, routes on a map.

## The moves from a position

```sql
SELECT m.san, m.uci,
       count(DISTINCT mine.game_id) AS games,
       count(DISTINCT mine.game_id) FILTER (WHERE mine.outcome = 'win') AS wins,
       ...
FROM moves m
JOIN game_moves gm ON gm.move_id = m.id
JOIN mine          ON mine.game_id = gm.game_id
WHERE m.from_position_id = ?
GROUP BY m.id, m.san, m.uci
ORDER BY games DESC, m.san
```

Lesson 13's walk, forwards this time: the position's moves (the
`one_row_per_move` index again), then the games that played each one (V11's
index on `game_moves.move_id`), kept to your games with the chosen colour
(`mine`).

### Why count(DISTINCT ...)

A game can come back to a position. In `1.Nf3 Nf6 2.Ng1 Ng8 3.Nf3` the
knights go out and back, the starting position comes round again, and Nf3
is played from it twice. `game_moves` has two rows for that game and that
move, so `count(*)` would say 2 games. `count(DISTINCT mine.game_id)`
counts each game once. The test
`countsAGameOnceWhenItPlaysTheSameMoveFromARepeatedPosition` is that game;
with plain `count`, exactly that test failed (the mutation check).

### Whose move is it?

The page says "Your moves" or "Their replies". The issue suggested working
it out from the ply (odd plies are White's), but the position already says:
the second field of a FEN is `w` or `b`.

```java
public boolean whiteToMove() {
    return fen.split(" ")[1].equals("w");
}
```

It's your move when that agrees with your colour. The template says it in
one line: `mine=${line.whiteToMove() == (color == 'white')}`.

Won, drawn and lost are always **from your side**, even for the opponent's
replies: after 1.e4, "c6: 59.3%" means you scored 59.3% in games where the
opponent answered c6.

## The links

Every link on the page is an address of moves:

| Link | Built by | Example |
|---|---|---|
| A move in the table | `line.movesThen(move.uci())` | `e2e4,e7e5` + `g1f3` |
| A step in the path | `line.movesThrough(step)` | the moves up to and including that step |
| Switch colour | `line.moves()` with the other colour | the same position, from your other games |
| Start | `moves=''` | the starting position |

They're methods on `Line`, plain Java with their own unit tests
(`LineTest`), so the template only puts them in place. `TreeStep.label()`
numbers White's moves the way they're written down: `1. e4`, `e5`,
`2. Nf3`.

## On your data

- As White: 1.e4 in 1,526 games (51.9%), then 1.d4 in 15. The ten first
  moves add up to 1,569, your number of games as White on the results page.
- After 1.e4, the replies add up to 1,525: one game ended after your first
  move.
- As Black, opponents played 1.e4 in 1,143 games; after 1.e4 d6 2.d4 Nf6 the
  page names the Pirc Defense (V13's `opening_id` again).

The starting position is the busiest in the tree, and its moves take
19 ms; every other position has fewer games.

## How it was built

| Commit | Step |
|---|---|
| `test: expect an opening tree of the player's own games, move by move` | Red: 27 new test cases |
| `feat: describe a line of moves and the moves played from where it ends` | `Line`, `TreeStep`, `TreeMove` |
| `feat: walk a line with a recursive query, and count the moves played from it` | The queries |
| `feat: show the opening tree, with the position in the address` | The page |
| `feat: link the opening tree from the player page` | Green: 256 tests |
| `docs: time the opening tree's queries` | 0.3 ms and 19 ms |

**Mutation checks:**

| Broken on purpose | Tests that failed |
|---|---|
| `count(...)` instead of `count(DISTINCT ...)` | `countsAGameOnceWhenItPlaysTheSameMoveFromARepeatedPosition` |
| The colour left out of `mine` | `countsOnlyGamesWithTheChosenColour` |

## Your turn

Write a recursive query in `psql` that counts upwards: start from
`SELECT 1 AS n`, and in the repeated part select `n + 1` while `n < 10`.
Then change the stop condition and see what happens when there isn't one.
(Press Ctrl+C. That's why every recursive query needs a way to stop.)
