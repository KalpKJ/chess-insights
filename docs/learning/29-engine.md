# Lesson 29: talking to a chess engine

A drill card (#29) asks "what's the better move here?", so the app has to
know the answer. Your own games give one for only 48 of your 268 leaks.
At planning you chose **Stockfish**, the strongest free chess engine, run on
your own computer. This lesson is #80's first half: getting Java and
Stockfish to talk. The second half saves what Stockfish says about every
leak.

## An engine is just another program

Stockfish isn't a library you add to `pom.xml`. It's a program, like `psql`,
that you start and type commands into. Try it yourself in PowerShell:

```powershell
& "C:\tools\stockfish\stockfish\stockfish-windows-x86-64-universal.exe"
```

then type these lines, pressing Enter after each:

```
uci
position startpos moves e2e4 e7e5
go depth 18
quit
```

It answers line by line. That conversation follows a protocol called
**UCI** (Universal Chess Interface): chess GUIs such as Arena and the
Lichess analysis board use the same lines. Here is a trimmed version of
one exchange:

| We send | Stockfish answers |
|---|---|
| `uci` | `id name Stockfish 19` … `uciok` |
| `setoption name MultiPV value 3` | (nothing) |
| `isready` | `readyok` |
| `position fen rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 1` | (nothing) |
| `go depth 18` | many `info …` lines, then `bestmove g1f3 ponder b8c6` |

- **`uci`** asks the program to speak UCI, and it introduces itself. We keep
  its name to save beside every analysis.
- **`MultiPV 3`** asks for the best **3** lines, not just one: a drill accepts
  any of them if it's nearly as good as the best.
- **`isready`** waits until the setting has been applied. UCI says nothing
  back to `setoption`, so this is how we know it's done.
- **`position fen …`** sets up the board. Our database keeps only FEN's first
  four fields (lesson 5); UCI wants six, so `UciEngine` adds `0 1`.
- **`go depth 18`** searches 18 half-moves ahead. That takes about 1.4 s
  per position on your laptop.

## Reading the answers

While it searches, Stockfish reports what it's thinking:

```
info depth 18 seldepth 34 multipv 1 score cp 20 nodes 979965 … pv g1f3 b8c6 f1b5 …
info depth 18 seldepth 27 multipv 2 score cp 10 nodes 979965 … pv b1c3 g8f6 …
info depth 18 seldepth 29 multipv 3 score cp 7  nodes 979965 … pv f1c4 g8f6 …
bestmove g1f3 ponder b8c6
```

Only four words matter to us:

- **`multipv 2`**: which of the 3 lines this is (its rank).
- **`score cp 20`**: the evaluation in **centipawns**, hundredths of a pawn,
  from the side to move's point of view: +20 is a fifth of a pawn better.
  Instead of `cp`, a line can say **`score mate 3`** (mate in 3) or
  `score mate -2` (being mated in 2).
- **`pv g1f3 b8c6 …`**: the "principal variation", the line it expects.
  Its first move is the move being scored.

It sends lines like these for depth 1, 2, 3 and so on up to 18, so
`UciEngine` keeps a map from rank to move and lets each later line replace
the earlier one. When `bestmove` arrives, the map holds the deepest result
for each rank:

```java
Map<Integer, EngineMove> byRank = new TreeMap<>();   // a TreeMap keeps its keys in order: 1, 2, 3
for (String line = next(); !line.startsWith("bestmove"); line = next()) {
    EngineMove move = parseInfo(line);
    if (move != null) {
        byRank.put(move.rank(), move);
    }
}
return List.copyOf(byRank.values());
```

`parseInfo` walks the words with a `switch`, and returns `null` for lines
that aren't a scored move: `info string …` (free text), `info depth 18
currmove …` (no score), and scores marked **`lowerbound`** or
**`upperbound`**. Those mean "at least" or "at most" this much, reported
partway through a search; only an exact score is the move's evaluation.
The test `ignoresScoresThatAreOnlyBounds` checks this, and the mutation
check below shows it would catch a mistake.

### Scoring one particular move

A drill also needs your **usual** move's evaluation, even when it's not in
the top 3. UCI can do that too:

```
go depth 18 searchmoves f1c4
```

`searchmoves` restricts the search to that first move. With MultiPV 1, the
one line that comes back is that move's evaluation. That's
`Engine.evaluate(fen, uci, depth)`.

## Mates and centipawns in one number

`Evaluation` holds either centipawns or a mate, never both:

```java
public record Evaluation(Integer centipawns, Integer mate) {
    public Evaluation {
        if ((centipawns == null) == (mate == null)) {
            throw new IllegalArgumentException(…);
        }
        …
    }
```

`(a == null) == (b == null)` is true when both are missing **or** both are
present: both are mistakes. A record's **compact constructor** (no
parameter list) runs before the fields are set, so a wrong `Evaluation` can
never exist.

#29 will need to ask "is this move within 0.3 pawns of the best?", and
that needs mates and centipawns on one scale. `asCentipawns()` puts any mate
far above any real score, and nearer mates higher:

| Evaluation | `asCentipawns()` |
|---|---|
| mate in 1 | 99,999 |
| mate in 5 | 99,995 |
| +12.00 | 1,200 |
| −12.00 | −1,200 |
| mated in 5 | −99,995 |
| mated in 1 | −99,999 |

`describe()` writes the same values for people: `+0.20`, `-1.45`,
`mate in 3`, `mated in 2`.

## Testing a conversation without the program

Starting the real Stockfish in every test would be slow, and it needs the
program to be installed. So `UciEngine` doesn't talk to a `Process`
directly. It talks to a small interface:

```java
interface UciChannel extends AutoCloseable {
    void send(String line);
    String readLine();     // null once the program has quit
    void close();
}
```

This is **dependency inversion** again (lessons 2 and 7): `UciEngine`
depends on the idea of "two pipes of text", not on a real process. There are
two implementations:

- **`ProcessUciChannel`** starts the real program with `ProcessBuilder`.
  `send` writes a line and **flushes**. Without the flush, the line could
  sit in Java's buffer, and both sides would wait for each other forever.
- **`ScriptedUciChannel`**, in the tests, is a **stub**: it records what was
  sent, and replies with lines the test scripted ("when you see `go`, answer
  with these"). A test can play any situation that way: mates, bound scores,
  no legal moves, or an engine that never answers (`readLine` returns
  `null`, and `UciEngine` throws `EngineException`, "The engine stopped
  answering").

Then **one** test class, `StockfishTest`, talks to the real program. It
checks that the two really understand each other: it finds a mate in one,
and 1.e4 e5's top moves include Nf3. If Stockfish isn't installed, JUnit's
`assumeTrue` **skips** the class instead of failing it. On your machine the
path comes from `local.properties` (`stockfish.path`); on CI, the workflow
now installs Ubuntu's `stockfish` package and sets `STOCKFISH_PATH`.

### One search at a time

A Stockfish process does one search at a time. If two threads both sent
`go`, their `info` lines would interleave. So `topMoves`, `evaluate` and
`close` are **`synchronized`**: Java lets only one thread at a time into a
synchronized method of the same object, and the others wait their turn.

## The licence

Stockfish is GPL-3.0. Software that *includes* GPL code generally has to be
GPL too. Chess Insights doesn't include it: Stockfish is a separate program,
installed separately, and the two only exchange lines of text, the same as
any chess GUI that supports engines. `THIRD_PARTY_NOTICES.md` lists it as
"used, not included".

## Mutation check

Changing `case "lowerbound", "upperbound"` so it never matches made exactly
one test fail: `ignoresScoresThatAreOnlyBounds`. Without that case, the
"at most +0.01" bound line would replace the real +0.20 score.

## How it was built

| Commit | Step |
|---|---|
| `test: expect to ask Stockfish for a position's best moves over UCI` | Red: 19 new test cases, 4 of them with the real engine |
| `feat: ask a UCI engine such as Stockfish for a position's best moves` | `Evaluation`, `Engine`, `UciEngine`, the channels: green |
| `chore: install Stockfish on CI and note where it comes from` | CI, `THIRD_PARTY_NOTICES.md` |

## Your turn

Start Stockfish in PowerShell as above. Paste the FEN of your top leak
(from the leaks page's link, or from `positions.fen`, adding ` 0 1`) after
`position fen`, then `setoption name MultiPV value 3` and `go depth 18`.
Which moves does it suggest, and is your usual move among them? Then try
`go depth 18 searchmoves` with your usual move, and compare the scores.

## Part 2: an analysis for every leak

Part 1 taught the app to ask. Part 2 asks about every leak, saves the
answers, and keeps them up to date.

### Two tables (V17)

```sql
CREATE TABLE position_analyses (
    position_id bigint PRIMARY KEY REFERENCES positions (id) ON DELETE CASCADE,
    engine      text NOT NULL CHECK (engine <> ''),
    depth       smallint NOT NULL CHECK (depth > 0),
    analysed_at timestamptz NOT NULL
);

CREATE TABLE analysed_moves (
    position_id bigint NOT NULL REFERENCES position_analyses (position_id) ON DELETE CASCADE,
    uci  text NOT NULL CHECK (…),
    san  text NOT NULL CHECK (…),
    rank smallint CHECK (rank BETWEEN 1 AND 3),
    centipawns integer,
    mate       integer CHECK (mate <> 0),
    CONSTRAINT centipawns_or_mate CHECK ((centipawns IS NULL) <> (mate IS NULL)),
    PRIMARY KEY (position_id, uci),
    CONSTRAINT one_move_per_rank UNIQUE (position_id, rank)
);
```

Things worth noticing:

- **One row per analysis, one per move.** That's the same parent and child
  shape as `games` and `game_moves`. The engine's name and depth belong to
  the analysis, not to each move, so they're stored once (normalisation,
  lesson 4).
- **`rank` may be empty.** 1 to 3 are the engine's choices. An empty rank
  marks a move evaluated on its own: your usual move, when it isn't in the
  top 3. `UNIQUE (position_id, rank)` allows any number of empty ranks,
  because in SQL `NULL` never equals `NULL`. Only one move can be rank 1.
- **`(centipawns IS NULL) <> (mate IS NULL)`** is `Evaluation`'s rule
  ("exactly one") again, now in the database. `<>` between two booleans is
  "exactly one of them is true".
- **`ON DELETE CASCADE` twice.** Deleting a position deletes its analysis,
  and that deletes its moves.
- **No link from `uci` to the `moves` table.** The engine's best move may be
  one nobody has ever played there, so it may not exist in `moves`. The
  same `CHECK` patterns keep the notation right instead.

The schema test checks seven broken rows in one parameterized test. The
first version checked two in one test, and failed for the wrong reason:

```
ERROR: current transaction is aborted, commands ignored until end of transaction block
```

Once PostgreSQL refuses a statement, it refuses **everything** in that
transaction until it's rolled back. Each test runs in one transaction, so
the second insert never got as far as being checked. The fix is one broken
row per run: a `@ParameterizedTest` with a `@CsvSource`, each row its own
transaction.

### What needs analysing

`JdbcLeaksRepository` gained a second job: listing every imported player's
leaks with the usual move at each (`everyLeak()`, 36 ms). It's the leaks
page's rule, written once for all players at once, kept in the class that
owns the rule. But the analyser doesn't depend on `LeaksRepository`. It
depends on a small interface:

```java
public interface LeakPositions {
    List<LeakPosition> everyLeak();
}
```

`JdbcLeaksRepository implements LeaksRepository, LeakPositions`. This is
the **interface segregation principle** (the I in SOLID): a class should
depend only on the methods it uses. The analyser never shows a leak, so it
never sees `leaksOf`. Its test passes a lambda, `() -> leaks`, as the whole
implementation.

A leak needs analysing if its position has no analysis, **or** if the
analysis lacks an evaluation of the usual move. After an import, your usual
move in a position can change:

```sql
SELECT NOT EXISTS (SELECT 1 FROM position_analyses WHERE position_id = ?)
    OR (CAST(? AS text) IS NOT NULL
        AND NOT EXISTS (SELECT 1 FROM analysed_moves WHERE position_id = ? AND uci = ?))
```

The mutation check: dropping the second half made exactly
`needsAnalysingUntilTheUsualMoveHasAnEvaluation` fail.

### When it runs: a chain of events

Lesson 19's import announces `GamesImported`, and `PositionResultsRefresher`
recomputes the saved view. The analyser must run **after** that refresh,
or it would read the old leaks. Rather than rely on the order Spring calls
listeners in, the refresher now announces what it did:

```
import ──GamesImported──▶ PositionResultsRefresher ──PositionResultsRefreshed──▶ LeakAnalyser
```

Each step knows only the event before it. `LeakAnalysisWiringTest` checks
the whole chain in the running app. It publishes `GamesImported` and checks
that the analyser hears `PositionResultsRefreshed`.

The analyser also runs once when the app starts (`ApplicationReadyEvent`),
to catch up on anything missed while it was stopped. That's how your 268
leaks got analysed: the first start after V17.

### In the background, one at a time

A search takes seconds, and an import shouldn't wait for 268 of them. So
the listener hands the work to an **executor** with exactly one thread
(`Executors.newSingleThreadExecutor`, lesson 22's idea with one worker):

- the import's thread returns at once;
- if two imports finish close together, their runs **queue** instead of
  sending two searches to one Stockfish at the same time. The second run
  finds nothing left to do and stops.

On shutdown, `shutdownNow` stops waiting for a half-finished analysis, and
the engine bean's `close()` tells Stockfish to `quit`.

### No engine? Then nothing happens

`stockfish.path` comes from `local.properties`. Without it, there's no
engine bean. `@ConditionalOnExpression` creates it only when the path isn't
blank. The analyser asks for it through an `ObjectProvider`, which gives
`null` when there is none, and then it logs "268 leaks wait for analysis;
set stockfish.path to analyse them" and stops. The test profile sets the
path to blank, so the app's tests never start Stockfish.

The engine bean is also **`@Lazy`**: it's created the first time the
analyser asks, on the analyser's thread. A wrong path is then logged there,
instead of stopping the whole app from starting.

### SAN from UCI

Stockfish answers in UCI (`g1f3`), and pages show SAN (`Nf3`). chesslib,
already used to read PGN (lesson 8), converts between them:

```java
MoveList moves = new MoveList(fenWithCounters);   // the position
moves.add(new Move(uci, toMove));                 // one move from it
return moves.toSanArray()[0];                     // "Nf3", "Qxf7#", "O-O"
```

### On your data

The first run analysed all 268 leaks in **22 min 42 s**, 5.1 s each on
average: Stockfish's top 3 moves for each, plus an evaluation of your usual
move in the 83 positions where it wasn't among them. The opening position
takes 1.4 s; middlegame positions take longer to reach depth 18. It's a
one-off: later imports only add new leaks.

One finding changes how #29 should be thought about:

| Your usual move in a leak | Leaks |
|---|---|
| In Stockfish's top 3, within 0.3 pawns of its best | 162 of 268 |
| More than a pawn worse than its best | 23 |

So in most of your leaks, the move you play is fine. You score badly
**later** in those games, not because of the move made in that position.
A drill that only asks "find a top-3 move here" would mark you right on 162
of 268 cards. That's a question to settle before building #29.

| Commit | Step |
|---|---|
| `test: expect every leak's position to be analysed and saved` | Red: 26 new test cases |
| `test: check one broken rule per run, since a refused insert ends the transaction` | The schema test, fixed |
| `feat: save what an engine says about a position (V17)` | The tables, `JdbcAnalysisRepository` |
| `feat: list every imported player's leak positions with the usual move` | `LeakPositions` |
| `feat: analyse every leak in the background once the leaks are refreshed` | `LeakAnalyser`, the events, the engine bean: green |
| `docs: time the analysis, and lesson 29 part 2` | 36 ms; 22 min 42 s |

### Your turn, part 2

In `psql`, list your top leak's analysis:

```sql
SELECT san, rank, centipawns, mate
FROM analysed_moves
WHERE position_id = (SELECT position_id FROM position_analyses ORDER BY analysed_at LIMIT 1)
ORDER BY rank NULLS LAST;
```

Is your usual move there? If its rank is empty, how far below the best is
it? Then write the query that counts how many of your leaks have a usual
move more than 100 centipawns below rank 1. You should get 23.
