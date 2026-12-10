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
