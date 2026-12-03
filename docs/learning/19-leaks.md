# Lesson 19: leaks, saved answers and announcements

#23 is the insight Sprint 3 was building towards: a list of the positions
where you lose the most, so you know what to study first. It brings four new
ideas: a **materialized view**, **events**, **LATERAL** subqueries and
**window functions over a whole result**.

## What a leak is

From the issue, agreed at sprint planning:

- a position **with you to move**,
- reached in **at least 5** of your games,
- where your score from there is **below your overall score** with that
  colour.

They're ordered by **cost**: games × (overall score − score there). That's
the number of points those games scored below your usual. 20 games at 30%
instead of 50% score 6 points instead of 10, a cost of 4. A small drop in a
position you reach all the time can cost more than a big drop in a rare one,
and the cost says which.

"With you to move" is about the ply: as White it's your turn after Black's
moves (even plies), as Black after White's (odd plies).

```sql
WHERE gm.ply % 2 = CASE pg.color WHEN 'white' THEN 0 ELSE 1 END
```

`%` is the remainder, so `ply % 2` is 0 for even plies and 1 for odd ones.

## First try: 450 ms to 1 second

The straightforward query takes each of your games, every position in it
with you to move, groups by position, and keeps the groups below your usual
score. On your 3,130 games that's 92,828 rows on every visit to the page.
`EXPLAIN ANALYZE` showed where the time went:

| Step | Time |
|---|---|
| Looking up the 92,828 moves one by one | ~110 ms |
| Two sorts that didn't fit in memory and spilled to disk (`external merge  Disk: 3824kB`) | ~150 ms |
| Grouping | ~70 ms |

Two experiments, both rolled back:

- **More memory.** `work_mem` (4 MB by default) is how much memory one sort
  may use before writing to disk. At 32 MB, with hash joins forced on: 300 ms.
  Better, but tuning can't remove the work itself.
- **Fewer candidates.** Only 928 positions were reached 5 or more times, so
  start from those. 237 ms: they're the early positions, each reached by
  hundreds of games, so it was most of the same rows.

The work was the problem, not how it was done.

## The fix: save the answer

The answer only changes when games are added, and that happens rarely. So
work it out once and keep it. That's a **materialized view** (V15):

```sql
CREATE MATERIALIZED VIEW position_results AS
WITH visits AS (
    SELECT DISTINCT pg.player_id, pg.color, pg.game_id,
                    m.to_position_id AS position_id,
                    CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END AS points
    FROM player_games pg
    ...
)
SELECT player_id, color, position_id, count(*) AS games, sum(points) AS points
FROM visits
GROUP BY player_id, color, position_id;
```

Compare it with the views you already know:

| | Lesson 4's `player_games` (a view) | `position_results` (a materialized view) |
|---|---|---|
| What's stored | Only the query | The query **and its result** |
| Reading it | Runs the query every time | Reads the saved rows |
| Up to date? | Always | Only as of its last `REFRESH` |

Reading 80,335 saved rows instead of deriving them: the leaks query went
from 450 ms to **11 ms**, with the same leaks (checked with a checksum).

The price is the second row of that table: it's **stale until refreshed**.

### REFRESH ... CONCURRENTLY

```sql
REFRESH MATERIALIZED VIEW CONCURRENTLY position_results;
```

A plain `REFRESH` empties the view and fills it again (0.4 s), and anyone
reading it waits until it's done. `CONCURRENTLY` builds the new result beside
the old one and swaps them, so a page opened meanwhile reads the old rows. It
takes longer (about 1.2 s) and needs a `UNIQUE` index, so PostgreSQL can tell
which rows changed. V15 creates one:
`(player_id, color, position_id)`.

## Who refreshes it? An announcement

The view must be refreshed after an import adds games. The obvious way would
be for `GameImportService` to call the refresher. But then the import
(package `importing`) would depend on the insights (package `insights`),
and every future saved summary would mean changing the import again.

Instead, the import **announces** what happened, and doesn't know who
listens:

```java
// GameImportService, once everything is saved
if (added > 0) {
    events.publishEvent(new GamesImported(username, added));
}
```

```java
// PositionResultsRefresher, in insights
@EventListener
void gamesImported(GamesImported event) {
    refresh();
}
```

Spring delivers each published event to every method marked `@EventListener`
that takes that type. This is the **observer pattern**: one side announces,
any number of others react. The arrow in the architecture diagram now points
the right way: insights know about imports, imports don't know about
insights. That's the D in SOLID, dependency inversion.

Three tests check the three links:

| Test | Checks |
|---|---|
| `announcesThatGamesWereAddedOnceTheyAreSaved` | The import announces (a recording spy, `RecordingEventPublisher`, stands in for Spring) |
| `isRefreshedWhenAnImportAddsGames` | The refresher brings the view up to date |
| `PositionResultsRefreshWiringTest` | Spring really delivers one to the other, in the whole running app |

The third uses `@MockitoSpyBean`: the real refresher, watched, so the test
can ask "was `gamesImported` called?". With `@EventListener` removed on
purpose, exactly that test failed.

## The leak query

Reading the view is short. Two new pieces of SQL do the rest.

### count(*) OVER (): the total before LIMIT

The page shows the 20 most costly leaks and says how many there are in all.

```sql
SELECT ..., count(*) OVER () AS total
FROM position_results pr ...
ORDER BY cost DESC
LIMIT 20
```

`OVER ()` with nothing in the brackets makes the window the **whole
result**. Window functions are worked out before `LIMIT`, so every one of
the 20 rows carries the full count: 268. One query instead of two. The games
page does the same ("the 100 most recent of 1,143 games").

### LATERAL: a subquery per row

For each leak shown, the page needs two more things: a line of moves that
reaches it (for the tree and games links), and the move you usually played
there. A subquery in `FROM` normally can't see the other tables; a
**LATERAL** one can, and runs once per row:

```sql
FROM leaks l
LEFT JOIN LATERAL (
    SELECT m.san, m.uci, count(DISTINCT gm.game_id) AS games
    FROM moves m ...
    WHERE m.from_position_id = l.position_id     -- l is this row's leak
    GROUP BY m.id, m.san, m.uci
    ORDER BY games DESC, m.san
    LIMIT 1
) usual ON true
```

`LEFT JOIN ... ON true` keeps the leak when the subquery finds nothing: a
position where every game ended (you resigned or ran out of time there) has
no "usual move". The page says "Every game ended here", and
`hasNoUsualMoveWhereEveryGameEnded` checks it.

The line comes from the newest game that reached the position: its moves up
to there, gathered in order with `array_agg(m.uci ORDER BY gm.ply)`. A
position can be reached by different move orders; any one of them leads the
tree and the games page to the same position.

Twenty leaks × two lookups each: 35 ms in all.

## The games page

"Links to the games it comes from" needed a page that didn't exist:
`/players/{username}/games?color=black&moves=e2e4,c7c6,d2d4`, the same
address shape as the tree, so the tree links to it too. Reading `?moves=`
moved into one class, `MovesParam`, now used by both pages (the
`refactor:` commit). Only `https://www.chess.com/` links become links, the
same allow list as the import page's failures.

## On your data

268 leaks. The top ones, as Black:

| Position | Games | You | Usually | Cost |
|---|---|---|---|---|
| 1. e4 | 1,143 | 49.1% | 50.2% | 11.8 |
| 1. e4 d6 2. Nf3 | 268 | 47.2% | 50.2% | 7.9 |
| 1. e4 c6 2. d4 (Caro-Kann) | 64 | 39.8% | 50.2% | 6.6 |
| 1. e4 d6 2. Bc4 Nf6 3. d3 | 37 | 32.4% | 50.2% | 6.6 |

The first row shows how the cost works: you score only 1.1 points below
your usual against 1.e4, but you face it so often that it adds up. The third
is the opposite: rarer, but 10 points below.

## How it was built

| Commit | Step |
|---|---|
| `test: expect leaks, the games behind them, and a refresh after each import` | Red: 38 new test cases |
| `feat: announce when an import has saved new games` | `GamesImported` |
| `feat: save each player's results per position, refreshed after every import` | V15, `PositionResultsRefresher` |
| `refactor: read the moves from the address in one place` | `MovesParam` |
| `feat: find the positions where a player scores below their usual, most costly first` | The query |
| `feat: list a player's games that reached a position` | The games query |
| `feat: show the leaks and the games behind a position, linked from the tree` | The pages |
| `feat: link the leaks from the player page` | Green: 294 tests |
| `test: check Spring delivers the import's announcement to the refresher` | 295 |
| `fix: group the thousands in a leak's usual-move count` | Found on real data: "906 of 1143" |

**Mutation checks:**

| Broken on purpose | Tests that failed |
|---|---|
| `pr.games > 5` instead of `>= 5` | 6 leak tests (their positions have exactly 5 games) |
| Announcing even when nothing was added | `announcesNothingWhenNoGameWasAdded` |
| `@EventListener` removed | `refreshesWhenAnImportAnnouncesNewGames` |

## Your turn

`position_results` can answer other questions. Write a query in `psql` for
your **strengths**: positions reached in at least 10 games where you score
**above** your usual, best first. Start from the leak query in
`scripts/queries/leaks.sql`, keep the `me` and `overall` steps, drop the
`LATERAL` parts, and think about which comparison and which order flip.
