# Lesson 14: whose games are these?

The database holds 2,783 players: you, and every opponent you've met. Every
insight in Sprint 3 says "*my* results", so the app first needs to know who
"me" is. This lesson adds that (#54): a small table, a change to the
import, a page per imported player, and a list on the home page.

## The design you chose

At sprint planning there were three options:

| | Where "me" is stored | Trade-off |
|---|---|---|
| **A (chosen)** | A table, `imported_players` | Any number of imported players; the database knows who was imported and when |
| B | One username in `application.properties` | Simplest, but single-user, and the setting can disagree with the data |
| C | Only in the address, `/players/{username}` | No schema change, but every opponent with one game looks like a user |

## The table

```sql
CREATE TABLE imported_players (
    player_id         bigint      PRIMARY KEY REFERENCES players (id) ON DELETE CASCADE,
    first_imported_at timestamptz NOT NULL,
    last_imported_at  timestamptz NOT NULL,
    CONSTRAINT last_import_not_before_first CHECK (last_imported_at >= first_imported_at)
);
```

- **`player_id` is both the primary key and a foreign key.** As a foreign
  key, it must be a real player. As the primary key, each player has at most
  one row. Together they make a **one-to-zero-or-one** relationship: every
  imported player is a player, but most players aren't imported. In the ER
  diagram that's `players ||--o| imported_players`.
- Why not a `boolean imported` column on `players` instead? It would work,
  but the dates would then sit on every opponent's row too, always empty.
  A separate table holds facts only about the players they're true of.
- `ON DELETE CASCADE`: if a player row is ever deleted, their "imported"
  row goes with it.

## Recording an import

```sql
INSERT INTO imported_players (player_id, first_imported_at, last_imported_at)
SELECT id, ?, ?
FROM players
WHERE chess_com_uuid = ?
ON CONFLICT (player_id) DO UPDATE SET last_imported_at = EXCLUDED.last_imported_at
```

Two techniques in one statement:

- **`INSERT ... SELECT`** instead of `INSERT ... VALUES`. The row is built
  from the player found by their Chess.com id. If there's no such player
  (they had no games, so none were stored), the `SELECT` finds nothing and
  **no row is inserted**: no error, nothing to clean up.
- **The upsert from lesson 9**, but changing only `last_imported_at`.
  `EXCLUDED` means "the row we tried to insert", so a second import keeps
  the first date and moves the last one.

### Finding "me" in the games

The import knows the **username** that was typed; the database works with
Chess.com's permanent **id**. The service finds the id in the games
themselves: whichever side has that username.

```java
private static UUID idOf(String username, ChessComGame game) {
    for (ChessComPlayer side : List.of(game.white(), game.black())) {
        if (side.username().equalsIgnoreCase(username)) {
            return side.uuid();
        }
    }
    return null;
}
```

`equalsIgnoreCase`, because Chess.com treats `kalp1610` and `Kalp1610` as
the same player. The mutation check proved it matters: with plain `equals`,
exactly `recognisesThePlayerWhateverTheCaseTheirNameWasTypedIn` failed.

### A clock you can control

The service records **when** the import happened. Calling `Instant.now()`
would make that impossible to test: the value changes every time. So the
service asks for a `java.time.Clock` in its constructor, like any other
dependency:

```java
importedPlayers.recordImport(player, clock.instant());
```

The app gets the real one from a small `@Configuration` class
(`Clock.systemUTC()`). The tests get `Clock.fixed(NOW, ZoneOffset.UTC)`, a
clock stopped at one moment, so they can check the exact time recorded.
It's dependency injection again, applied to time.

## The player page and a 404

```java
@GetMapping("/players/{username}")
ModelAndView player(@PathVariable String username) {
    return players.findByUsername(username)
            .map(player -> new ModelAndView("player").addObject("player", player))
            .orElseGet(() -> new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                    .addObject("username", username));
}
```

- **`{username}` and `@PathVariable`**: part of the address becomes a
  parameter. `/players/Kalp1610` calls `player("Kalp1610")`.
- **`Optional`**: `findByUsername` returns either a player or "empty".
  `map` says what to do with a player; `orElseGet` says what to do if
  there's none. No `null` checks.
- **`ModelAndView`** bundles the template, its values and, here, the
  **status code**. A page for someone never imported answers `404 Not
  Found`, not `200 OK`, so browsers, search engines and tests know the
  address isn't a real page, while the person still gets a friendly page
  with a link to the import.

The lookup ignores case (`WHERE lower(p.username) = lower(?)`), so
`/players/kalp1610` works too.

### One query, two uses

The list on the home page and the single player share their SQL. The only
difference is a `WHERE` line, put into the text with `formatted`:

```java
jdbc.query(SUMMARIES.formatted("WHERE lower(p.username) = lower(?)"), ..., username)
```

That's not the "gluing values into SQL" warned about in chapter 4: the
inserted piece is fixed text written in the code, never something a user
typed. The username still travels as a `?` parameter.

### Counting with a LEFT JOIN

```sql
FROM imported_players ip
JOIN players p            ON p.id = ip.player_id
LEFT JOIN player_games pg ON pg.player_id = ip.player_id
...
count(pg.game_id) AS games
```

`LEFT JOIN` keeps the player even with no matching games. Then
`count(pg.game_id)` counts only the matched rows. `count(*)` would count
the player's own row and say "1 game" for a player with none.

## On real data

The table is new, so your earlier import wasn't in it. Importing your
username again (24 seconds: nothing new, 3,130 already stored) recorded you.
Then:

- the home page lists you, with 3,130 games and your latest game's date,
  linking to `/players/Kalp1610`;
- `/players/kalp1610` (lowercase) shows the same page;
- an opponent's address answers `404` with "… hasn't been imported".

The list query takes 7.7 ms (in `docs/performance.md`).

## How it was built

| Commit | Step |
|---|---|
| `test: expect imported players to be remembered, listed and given a page` | Red: 16 new test cases |
| `feat: add a table for the players whose games were imported` | V12 |
| `feat: record and read imported players` | The repository |
| `feat: remember whose games an import brought in, and when` | The service, and the clock |
| `feat: give each imported player a page, and a 404 for anyone else` | |
| `feat: list the imported players on the home page` | Green: 166 tests |

## Your turn

Open `/players/` followed by your username in a different mix of capitals.
Then look up, in `JdbcImportedPlayerRepository`, which line makes that work,
and think about what would go wrong if two players' names differed only in
case. (Can that happen on Chess.com?)
