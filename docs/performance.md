# Performance

How fast the app's queries and the import are, how that's measured, and why
each index exists. Every insight query (#19–#23) adds a row to the table
below before its pull request is merged; the rule is **under 100 ms on the
real database**.

## How a query is measured

```
python scripts/measure.py scripts/queries/<query>.sql
```

[`scripts/measure.py`](../scripts/measure.py) runs the query under
`EXPLAIN (ANALYZE)`: PostgreSQL executes it for real and reports how long
the execution took and how it found the rows. One warm-up run is thrown
away (it reads the data from disk into memory), then 7 runs are timed and
the **median** is reported, so one slow run can't decide the result. It
also prints each table access, e.g. `Index Scan on moves using
moves_to_position_id` or `Seq Scan on game_moves` (the whole table read).

The query files in [`scripts/queries/`](../scripts/queries) stand in for an
imported player with "the player with the most games", so no username is
written into the repository.

Unless a row says otherwise, timings are from the real database on the
development laptop, with 3,130 games: 159,800 positions, 160,962 moves and
185,702 game moves.

## Queries

| Query | Used by | Median | How the rows are found |
|---|---|---|---|
| [A player's results](../scripts/queries/a-players-results.sql) | #19 and every insight | 8.9 ms | whole `games` table (3,130 rows: cheaper than an index) |
| [Games reaching a position](../scripts/queries/games-reaching-a-position.sql) | #22, #23 | 3.1 ms | indexes all the way |
| [Moves from a position](../scripts/queries/moves-from-a-position.sql) | #22 | 2.5 ms | indexes all the way |
| [Imported players](../scripts/queries/imported-players.sql) | #54: home page, player page | 7.7 ms | whole `games`, `players` (2,783 rows) and `imported_players` (1 row) tables: all small |
| [Results by colour and time control](../scripts/queries/results-by-colour-and-time-control.sql) | #19 | 15.3 ms | whole `games` table, read for both colours (the view is a `UNION ALL`) |
| [Daily closing ratings](../scripts/queries/daily-ratings.sql) | #21 | 15.2 ms | whole `games` table; `ROW_NUMBER()` over the player's rows |
| [Best ratings](../scripts/queries/best-ratings.sql) | #21 | 14.5 ms | whole `games` table; `DISTINCT ON` |

## Indexes, and the timings that justified them

PostgreSQL creates an index for every primary key and `UNIQUE` constraint
by itself, but **never for a foreign key**. Every foreign key was checked:

| Foreign key column | Index? | Why |
|---|---|---|
| `moves.from_position_id` | already covered | First column of the `one_row_per_move` UNIQUE index `(from_position_id, uci)`. An index can be used for its first column alone |
| `game_moves.game_id` | already covered | First column of the primary key `(game_id, ply)` |
| `moves.to_position_id` | **added**, V10 | Walking the graph backwards (position ← moves) |
| `game_moves.move_id` | **added**, V11 | Every move's games, for counts and "show me the games" |
| `games.white_player_id`, `games.black_player_id` | not added | A player's games are 3,130 rows read in under 10 ms; no query needs more yet. Revisit if many players are imported |
| `positions` and `players` columns | n/a | Referenced, not referencing |

### V10 and V11: before and after

Measured on 2 December 2026, same queries, same data:

| Query | Before | After | Plan before → after |
|---|---|---|---|
| Games reaching a position | 78 ms | 3.1 ms | `Seq Scan` on `moves` and `game_moves` → index scans |
| Moves from a position | 75 ms | 2.5 ms | `Seq Scan` on `game_moves` → `Index Only Scan` |

Both were under 100 ms already, but the tree (#22) and the leaks (#23) run
them once per row shown, and they grow with every import: a sequential scan
reads every row of `game_moves` (185,702 now) every time.

### The cost: saving is slower

Every index must be updated on every insert. Importing the 583-game sample
month into an empty test database, three runs each:

| | Per game | Runs |
|---|---|---|
| Before V10/V11 | 54 ms | 59, 54, 54 |
| After | 64 ms | 64, 63, 65 |

About 10 ms more per game: a 3,130-game history takes about 30 seconds
longer to import (roughly 3 minutes 20 seconds in all). Imports are rare and
reading is constant, so the trade is worth it.

These numbers come from a scratch harness that runs the real
`GameImportService` with the real PGN reader and repository over the saved
sample month; it isn't part of the repository because the sample month is
personal game data.

## Correction

Sprint 2's notes on #24 said `moves.from_position_id` had no index and
blamed it for slow deletes of positions. It's covered by `one_row_per_move`
(see above); it was `to_position_id` that wasn't. The app never deletes
positions, so that slowness never affected it.
