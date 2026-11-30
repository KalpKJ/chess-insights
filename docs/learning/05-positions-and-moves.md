# Lesson 5: positions, moves and a graph in tables

Lesson 4 stored games. This one stores what happens *inside* them: every
position, and every move between positions. It's the design that makes the
interesting features possible later: "you've reached this position 40
times", the opening tree, and your leaks.

The tables are in `docs/database.md`, with the updated ER diagram.

## Writing a position down: FEN

Chess has a standard one-line text for a position, called FEN
(Forsyth–Edwards Notation). The starting position is:

```
rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1
```

Six fields, separated by spaces:

| Field | Here | Means |
|---|---|---|
| Placement | `rnbqkbnr/.../RNBQKBNR` | Rank 8 down to rank 1. Letters are pieces (upper case White, lower case Black), digits count empty squares. |
| Side to move | `w` | White to move |
| Castling | `KQkq` | Who can still castle, and which side |
| En passant | `-` | A square a pawn could capture onto en passant |
| Halfmove clock | `0` | Moves since the last capture or pawn move |
| Move number | `1` | The full move number |

### Why the last two fields are dropped

The same position can be reached on move 5 in one game and move 9 in
another. With the counters, those are two different texts, so the database
would think they're two positions. The counters only count; they don't
change what the position *is*. So `positions.fen` keeps the first four fields
only, and the table refuses anything else:

```sql
fen text NOT NULL UNIQUE
    CHECK (fen ~ '^([pnbrqkPNBRQK1-8]{1,8}/){7}[pnbrqkPNBRQK1-8]{1,8} [wb] (-|[KQkq]{1,4}) (-|[a-h][36])$')
```

`~` is PostgreSQL's "matches this regular expression". The pattern reads:
seven ranks each followed by `/`, an eighth rank, a space, `w` or `b`, the
castling rights or `-`, and an en passant square on rank 3 or 6, or `-`. It
can't check that each rank adds up to exactly 8 squares (that's beyond a
simple pattern), but it catches anything that isn't shaped like a position,
including a FEN with its counters left on.

### One more subtlety: en passant

Standard FEN writes an en passant square after *every* two-square pawn move,
even when no enemy pawn is there to capture. So after 1.d4, FEN says `d3`,
but after 1.Nf3 d5 2.d4 the very same position might be written with or
without it, depending on the last move. To keep one position, one text, the
import (sprint 2) will write the square only when a capture there is
actually possible. That's a rule the database can't check, so it's written
down in `docs/database.md` and in the import issue.

## Positions and moves are a graph

Think of every position as a point, and every move as an arrow from one
point to the next:

```
          Nf3            d5            d4
  start ───────> A ───────────> B ───────────> T
    │                                          ^
    │     d4             d5            Nf3     │
    └────────> C ───────────> D ───────────────┘
```

1.Nf3 d5 2.d4 and 1.d4 d5 2.Nf3 are different paths to the **same** position
T. That's a **transposition**, and it's common in real chess. Because T is
stored once, the app can see that both games reached it.

In tables:

- `positions`: the points. Each one once.
- `moves`: the arrows. `from_position_id`, `to_position_id`, and the move
  written two ways.
- `game_moves`: each game as a path: "at half-move 1, game 7 played arrow
  12; at half-move 2, arrow 30; ...".

## The design decision: functional dependencies

You chose option B: moves get their own table. Here's the reasoning in your
course's terms.

A **functional dependency** X → Y means "if you know X, Y is decided". In
chess:

```
(from_position, uci) → to_position, san
```

From a given position, the move `g1f3` always leads to the same next
position and is always written `Nf3`, whichever game it happens in. It's a
fact about the *position*, not about the game.

Option A put everything in `game_moves`: `(game_id, ply)` as the key, plus
the positions before and after and the move. That table has the dependency
above *inside* it, but `(from_position, uci)` isn't its key. That's exactly
what 3NF (strictly, BCNF) rules out: the move's details would be repeated in
every game that plays it. 1.e4 alone appears in most games ever played.

Option B gives the dependency its own table, `moves`, where
`(from_position_id, uci)` **is** a key: `UNIQUE (from_position_id, uci)`. Now
each fact is stored once. `game_moves` shrinks to just "which arrow at which
turn".

There's a practical bonus: the opening tree in sprint 3 is simply "the
arrows leaving this position, and how many games used each":

```sql
SELECT m.san, count(*) AS games
FROM moves m
JOIN game_moves gm ON gm.move_id = m.id
WHERE m.from_position_id = ?
GROUP BY m.san
ORDER BY games DESC;
```

## Two ways of writing a move: UCI and SAN

| | UCI | SAN |
|---|---|---|
| Example | `g1f3`, `e7e8q` | `Nf3`, `e8=Q` |
| Says | from-square, to-square, promotion | piece, (disambiguation), capture, square, check |
| Made for | computers: unambiguous, no position needed | people: what's printed in books |

UCI identifies the move, so it's in the unique constraint. SAN is what the
pages will show. SAN's pattern is the longest regular expression in the
project, because SAN has the most shapes: `e4`, `exd5`, `e8=Q`, `Nbd2`,
`R1e1`, `Qh4e1`, `O-O-O#`. One `@ParameterizedTest` feeds all of them through
the database to prove the pattern accepts them, and another feeds in junk
(`pawn to e4`, `0-0` written with zeros, `e8=K`) to prove it refuses those.

## Constraints worth knowing from this sprint

**A composite primary key:**

```sql
PRIMARY KEY (game_id, ply)
```

No single column identifies a row in `game_moves`; the pair does. "Game 7,
half-move 12" happens once. That one constraint also means a game can't have
two moves at the same turn.

**`ON DELETE CASCADE`:**

```sql
game_id bigint NOT NULL REFERENCES games (id) ON DELETE CASCADE
```

A game's list of moves means nothing without the game, so deleting a game
deletes its `game_moves` rows too. The shared `positions` and `moves` are
**not** deleted: other games may use them. A test checks both halves of that
sentence.

**A CHECK comparing two columns, again:**

```sql
CHECK (from_position_id <> to_position_id)
```

Every move changes the position, if only whose turn it is, so a move from a
position to itself is impossible.

**What the database doesn't check** (and the docs say so):

- that a game's moves join up (each one starting where the last ended);
- that moves are legal.

Both need real chess knowledge. The import uses a chess library, which can't
produce an illegal move or a broken path. Being honest about where each rule
is enforced is part of the design.

## The test that explains the design

`findsBothGamesThatReachAPositionByDifferentMoveOrders` builds the graph
above with real positions, plays both games into it, then asks:

```sql
SELECT count(DISTINCT gm.game_id)
FROM game_moves gm
JOIN moves m ON m.id = gm.move_id
WHERE m.to_position_id = ?
```

"How many games arrived at T?" Answer: 2. With FEN counters left on, or with
positions stored per game, the answer would be 1 and the transposition would
be invisible.

`count(DISTINCT ...)` matters here: a game could pass through the same
position twice (a repetition), and it should count once.

## How it was built

1. **Refactor first:** the test-data helpers moved out of `GamesSchemaTest`
   into `testsupport/TestData`, so both schema test classes share them.
   Tests stayed green (14/14).
2. **Red:** `PositionsSchemaTest`, 34 test cases (the parameterised tests
   count once per input), all failing with `relation "positions" does not
   exist`.
3. **Green, a migration at a time:**
   - `V4` positions: the 3 position tests passed.
   - `V5` moves: 29 passed, including every SAN and UCI case.
   - `V6` game_moves: all 34 passed.

55 tests in all now.

## Your turn

After merging, start the app once (so Flyway applies V4 to V6), then in psql
build the two-game transposition by hand: insert the six positions, the six
moves and two games' `game_moves`, and run the "how many games arrived at
T" query yourself. The FEN strings are at the top of `PositionsSchemaTest`.
It's the best way to make the graph idea click.
