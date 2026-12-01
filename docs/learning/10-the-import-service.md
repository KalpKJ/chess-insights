# Lesson 10: the import service

Three pieces exist now, each built and tested on its own:

| Piece | Lesson | Job |
|---|---|---|
| `ChessComClient` | 7 | Download a player's games |
| `PgnReader` | 8 | Turn a game's PGN into moves and positions |
| `GameRepository` | 9 | Store a game, all or nothing |

`GameImportService` is the conductor that makes them play together. It's
also the project's first **service**: the layer that holds a feature's
**rules** (chapter 2 of the guide said services only appear "where there
are rules", and here they are).

## The flow

```
importGames("alice")
  for each month          ← ChessComClient.archiveMonths
    for each game         ← ChessComClient.games
      worth keeping?      ← rule: standard chess, not aborted
        read its moves    ← PgnReader.movesOf
        translate it      ← rule: Chess.com codes → our terms
        save it           ← GameRepository.save (true: added, false: already stored)
      on a problem: note it as failed, carry on
return the summary: added, already stored, skipped, failures
```

## The rules, in their own class

Translating Chess.com's codes is pure logic: no network, no database, no
Spring. So it lives in its own small class, `ChessComGames`, and the
service just calls it. One class, one job.

### What gets skipped

```java
static boolean isImportable(ChessComGame game) {
    return "chess".equals(game.rules())
            && !"aborted".equals(game.white().result())
            && !"aborted".equals(game.black().result());
}
```

- **Variants** (Chess960 and others) aren't standard chess; the PGN reader
  would refuse them anyway (custom starting position).
- **Aborted games** never really started. Remember the trap from lesson 7:
  their PGN says `[Result "1/2-1/2"]` as if they were draws. Only the
  players' result codes say `aborted`, so the rule checks the codes, never
  the PGN.

### Translating results

Chess.com gives **one code per player**. The database stores **one result
per game** plus how it ended. The translation:

| White's code | Black's code | Result | Ended by |
|---|---|---|---|
| `win` | `checkmated` / `resigned` / `timeout` / `abandoned` | `1-0` | the loser's code, in chess words |
| `checkmated` / `resigned` / ... | `win` | `0-1` | the loser's code, in chess words |
| `agreed` | `agreed` | `1/2-1/2` | `agreement` |
| `repetition`, `stalemate`, `insufficient`, `50move`, `timevsinsufficient` | the same | `1/2-1/2` | `repetition`, `stalemate`, `insufficient_material`, ... |

Two lookup maps hold the words (`DECISIVE_ENDINGS`, `DRAWN_ENDINGS`), and
`outcomeOf` picks the right row. Anything else, such as a code Chess.com
invents next year, throws `UnknownResultException`, and that game is
counted as failed rather than guessed at. **Failing loudly beats storing
something wrong.**

## Carrying on after a bad game

```java
try {
    NewGame newGame = ChessComGames.toNewGame(game, pgnReader.movesOf(game.pgn()));
    if (games.save(newGame)) { added++; } else { alreadyStored++; }
} catch (UnreadablePgnException | ChessComGames.UnknownResultException e) {
    failures.add(new FailedGame(game.url(), e.getMessage()));
}
```

- The `try` is **per game**, so one bad game is noted (with its address and
  the reason) and the loop moves on to the next.
- Each `save` is its own transaction (lesson 9), so a game that fails
  half-way through saving never undoes the games saved before it.
- Only the two "this game is bad" exceptions are caught. A problem with
  **Chess.com itself** (`ChessComPlayerNotFoundException`,
  `ChessComUnavailableException`) isn't about one game, so it stops the
  import and goes back to the caller: the import page (#44) will turn it into
  a message.

`|` in a `catch` is a **multi-catch**: the same handling for either
exception type.

## The summary

```java
public record ImportSummary(int added, int alreadyStored, int skipped, List<FailedGame> failures) {
    public int failed() { return failures.size(); }
    public record FailedGame(String url, String reason) {}
}
```

`failed()` is computed from the list rather than stored, so the two can
never disagree: the same reasoning as `outcome` in the `player_games` view
(lesson 4). The `public ImportSummary { failures = List.copyOf(failures); }`
part is a **compact constructor**: it runs when the record is created, and
here makes a copy of the list nobody can change later.

## Testing with a stub and a fake

The service is tested as plain Java, fast and offline, with two test doubles
and one real piece:

| Collaborator | In the tests | Kind |
|---|---|---|
| `ChessComClient` | `StubChessComClient` | **Stub**: answers with games the test sets up |
| `PgnReader` | the real `ChesslibPgnReader` | Real: fast, pure, already tested |
| `GameRepository` | `FakeGameRepository` | **Fake**: really stores games, in a `Map` |

This is the project's first **fake**. Unlike a stub, it has working logic:

```java
public boolean save(NewGame game) {
    return games.putIfAbsent(game.chessComUuid(), game) == null;
}
```

`putIfAbsent` stores the game only if its id isn't there yet, and returns
the previous value (`null` if there was none). That's the same "already
stored" behaviour as the real repository, in one line, so tests like
`importingAgainAddsOnlyNewGames` can run an import twice and check the
second one adds nothing.

Why not just use the real database? Because the database part is already
tested (lesson 9). Here the subject is the **rules**, and with a fake the 21
test cases run in half a second.

### A parameterised table of results

```java
@ParameterizedTest(name = "White {0}, Black {1} -> {2} by {3}")
@CsvSource({
        "win,        checkmated,         1-0,     checkmate",
        "resigned,   win,                0-1,     resignation",
        "agreed,     agreed,             1/2-1/2, agreement",
        ...
})
void translatesChessComsResultCodesIntoTheDatabasesTerms(String white, String black, String result, String endedBy)
```

`@CsvSource` gives each run a row of values, separated by commas. The test
reads exactly like the translation table above, and each of its 12 rows is
reported as its own test.

**Mutation check:** with the aborted-games rule removed, exactly
`skipsAbortedGames` failed (the aborted game was no longer skipped, but
counted as a failure, since `aborted` isn't a known result).

## On real data

The service was run on the **587 real games** from the sample month, with
the real PGN reader and the real repository writing into the test database:

```
first import:  added 583, already stored 0, skipped 4, failed 0
second import: added 0, already stored 583, skipped 4, failed 0  (4 s)
PGN [Result] tag agrees with stored result in 583 of 583 games
```

That last line is an **independent cross-check**. Our result comes from the
players' codes; each PGN also has its own `[Result "1-0"]` tag, written by
Chess.com separately. They agree for every game, which makes it very likely
the translation is right.

## How it was built

| Commit | Step |
|---|---|
| `test: expect an import service that maps results, skips and survives bad games` | Red, with the stub and the fake |
| `feat: define the import summary` | The contract |
| `feat: translate Chess.com result codes into the database's terms` | The rules |
| `feat: import a player's games, month by month` | Green: 21 of 21 |

120 tests in all now.

## Your turn

Look at your own games on Chess.com: which ways have they ended? Find one
that ended by `timevsinsufficient` if you can (you ran out of time, but your
opponent couldn't have checkmated you, so it's a draw). Then guess how
`ChessComGames.outcomeOf` handles it, and check against the table above.
