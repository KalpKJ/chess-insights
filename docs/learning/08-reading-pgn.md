# Lesson 8: reading a game, move by move

Chess.com gives us each game as **PGN** text. The database wants something
else: every position, every move between positions, and each game as a
numbered list of moves (lesson 5). This lesson is about the piece in
between: `PgnReader`, which turns one into the other.

```
"1. e4 e5 2. Nf3 ..."   ──PgnReader──▶   ply 1: start ──e2e4 / e4──▶ position after 1.e4
                                          ply 2: that  ──e7e5 / e5──▶ position after 1...e5
                                          ...
```

## What PGN looks like

PGN (Portable Game Notation) is the standard text format for a chess game.
A real Chess.com game looks like this (shortened):

```
[Event "Live Chess"]
[Site "Chess.com"]
[White "alice_test"]
[Black "bob_test"]
[Result "1-0"]

1. e4 {[%clk 0:03:01.9]} 1... e5 {[%clk 0:03:00.8]} 2. Qh5 {[%clk 0:03:02.2]} ...
4. Qxf7# {[%clk 0:03:04.0]} 1-0
```

| Part | Example | What it is |
|---|---|---|
| Header lines | `[White "alice_test"]` | Facts about the game, as `[Name "value"]` |
| Move numbers | `1.` and `1...` | "Move 1, White" and "move 1, Black" |
| Moves | `e4`, `Qxf7#` | SAN, the notation people use (lesson 5) |
| Comments | `{[%clk 0:03:01.9]}` | Anything in `{ }`. Chess.com puts each player's clock time here |
| Result | `1-0` | At the very end: `1-0`, `0-1`, `1/2-1/2` or `*` (unfinished) |

## Two jobs, two tools

Reading a game takes two very different kinds of work:

1. **Text work:** strip away headers, comments, move numbers and the result,
   leaving just `e4 e5 Qh5 Nc6 Bc4 Nf6 Qxf7#`. That's done with **regular
   expressions** (patterns for text, as in the database's CHECK
   constraints).
2. **Chess work:** know what `Nf6` means in *this* position (which knight?
   is it legal?), play it, and write the new position as FEN. That needs the
   full rules of chess: how every piece moves, check, castling, en passant,
   promotion. Writing that ourselves would be a big project of its own, and
   easy to get subtly wrong. So we use a library.

### Choosing a library

Before adding any library, three questions (like the data in lesson 6):

| Question | chesslib |
|---|---|
| **Licence: may we use it?** | Apache 2.0: yes, including in public or commercial projects, as long as its licence notice is kept. Recorded in `THIRD_PARTY_NOTICES.md` |
| **Is it alive and trusted?** | Maintained (release 1.3.7, June 2026), widely used |
| **Are there alternatives?** | Searched Maven Central: only small or long-abandoned projects |

One more wrinkle: chesslib isn't on Maven Central, Maven's usual source. It's
published through **JitPack**, a service that builds libraries straight from
their GitHub source. Adding JitPack means trusting a second source of code,
so it was your decision. In `pom.xml`, Maven Central is listed first (every
other library still comes from there), and chesslib is pinned to exactly
version 1.3.7, so it can't change underneath us.

### Learning the library by experiment

Before writing a single test, a tiny throwaway program asked chesslib real
questions and printed the answers. That's the quickest way to learn a
library: don't guess what it does, ask it. The most important discovery:

```
1.e4 (no capture possible)
  getFen(false, true):  rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -
  getFen(false, false): rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3
```

`getFen(includeCounters, onlyIfCapturable)`. With `(false, true)` you get
**exactly our database rule**: no move counters, and an en passant square
only when a pawn could actually capture there. And the transposition from
lesson 5 shows why it matters:

```
1.Nf3 d5 2.d4   getFen(false, false): ... b KQkq d3
1.d4 d5 2.Nf3   getFen(false, false): ... b KQkq -      ← different text, same position!
both            getFen(false, true):  ... b KQkq -      ← same text
```

## The code

### The interface

```java
public interface PgnReader {
    List<PlayedMove> movesOf(String pgn);
}

public record PlayedMove(int ply, String fenBefore, String uci, String san, String fenAfter) {}
```

Same pattern as the Chess.com client: the import service will depend on
"something that reads PGN", not on chesslib. If we ever switched libraries,
only `ChesslibPgnReader` would change (dependency inversion again).

`PlayedMove` holds exactly what the database needs for one row of
`game_moves`: the positions before and after (for `positions`), the move
two ways (for `moves`), and the ply.

### Step 1: just the moves

```java
static String movetextOf(String pgn) {
    String text = HEADER.matcher(pgn).replaceAll("");          // [Name "value"] lines
    text = COMMENT.matcher(text).replaceAll(" ");              // {clock times}
    // ... variations in ( ), $-symbols ...
    text = RESULT.matcher(text.strip()).replaceAll("");        // 1-0 at the end
    text = MOVE_NUMBER.matcher(text).replaceAll(" ");          // 1. and 1...
    return text.strip().replaceAll("\\s+", " ");               // single spaces
}
```

Each `Pattern` is a regular expression, compiled once (`static final`) and
reused for every game. `replaceAll` swaps every match for a space. Two worth
reading closely:

- `\{[^}]*\}`: a `{`, then any characters that aren't `}`, then `}`. That's
  one comment.
- `[0-9]+\.(\.\.)?`: digits and a dot, optionally followed by two more dots.
  That's `12.` or `12...`.

Inside a Java string every `\` is written twice (`"\\{"`), because `\` also
means something in Java strings.

### Step 2: replay on a board

```java
MoveList moves = new MoveList();
moves.loadFromSan(movetext);           // chesslib works out each move
String[] san = moves.toSanArray();

Board board = new Board();             // the starting position
for (int i = 0; i < moves.size(); i++) {
    Move move = moves.get(i);
    String before = fen(board);
    if (!board.doMove(move, true)) { ... illegal ... }
    played.add(new PlayedMove(i + 1, before, move.toString(), san[i], fen(board)));
}
```

`move.toString()` is the move in UCI (`e2e4`); `san[i]` is the same move in
SAN, written by chesslib so it's always in one consistent style. Each move's
`fenBefore` is the previous move's `fenAfter`, which is what makes the game
a connected path through the position graph.

### Saying no clearly

A game that can't be read throws `UnreadablePgnException` with a message
saying why: an illegal move (`Ke3`), text that isn't chess, or a game that
starts from a **custom position** (Chess960 and other variants set a `[FEN]`
header). The import (#43) will count such games as failed and carry on with
the rest, rather than stopping or storing half a game.

## The tests

12 unit tests, plain Java, no Spring, no database: they run in about a
quarter of a second. Some highlights:

| Test | Proves |
|---|---|
| `readsAChessComGameWithHeadersAndClockComments` | Real Chess.com formatting is handled |
| `linksEachMoveToThePositionsBeforeAndAfterIt` | The moves form a connected path |
| `writesNoEnPassantSquareWhenNoCaptureIsPossible` / `...WhenACaptureIsPossible` | The en passant rule, both ways |
| `givesBothMoveOrdersOfATranspositionTheSamePosition` | Why the rule matters |
| `writesCastlingPromotionCheckAndMateTheWayTheDatabaseExpects` | Every SAN and UCI matches the `moves` table's CHECK patterns |
| `refusesAnIllegalMove`, `...TextThatIsNotAGame`, `...ACustomStartingPosition` | Clear errors |

The FEN, SAN and UCI patterns in the tests are the database's own patterns,
so if the reader ever produced something the database would refuse, a fast
unit test fails long before any import runs.

**Mutation check:** switching `getFen(false, true)` to `getFen(false, false)`
on purpose broke exactly the two en passant and transposition tests. Put
back, all 12 pass.

### And against real games

Examples are one thing; real data is another. The reader was also run over
**587 real Chess.com games** (one month of a public player's games,
downloaded while designing the tables in lesson 4):

```
games read 587, failed 0, moves 50611, bad FEN 0, bad SAN 0, bad UCI 0, 0.9 s
```

Every game read; every one of 50,611 moves and positions fits the database's
rules. (The first run of that check reported nonsense, because the script
wrote Windows line endings and split the file in the wrong places. The bug
was in the checking script, not the reader. Always ask whether a surprising
result is about the thing you're testing or about the test.)

## How it was built

| Commit | Step |
|---|---|
| `chore: add chesslib for the rules of chess` | Library (JitPack, pinned) |
| `docs: record the licences of the libraries and data we use` | `THIRD_PARTY_NOTICES.md` |
| `test: expect a PGN reader that gives every move with the positions around it` | Red |
| `feat: define the PGN reader and the moves it returns` | The contract |
| `feat: read PGN into moves and positions with chesslib` | Green: 12 of 12 |

90 tests in all now.

## Your turn

Copy the PGN of one of your own games from Chess.com (Share → PGN), and look
for each part from the table at the top. Then ask yourself: after your first
move, would the FEN have an en passant square? (Only if your opponent has a
pawn right next to the square your pawn skipped over.)
