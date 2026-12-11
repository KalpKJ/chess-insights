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
| [Results by opening](../scripts/queries/results-by-opening.sql) | #20 | 33 ms | indexes from the 372 named positions back to their games (V13); whole `games` table for the player's side |
| [Opening tree: walk a line](../scripts/queries/opening-tree-line.sql) | #22 | 0.3 ms | a recursive query: one `one_row_per_move` index lookup per move |
| [Opening tree: moves from a position](../scripts/queries/opening-tree-moves.sql) | #22 | 19 ms | the starting position, the busiest there is (1,569 games as White; 18.6 ms as Black): `one_row_per_move`, then `game_moves_move_id` (V11) |
| [Leaks](../scripts/queries/leaks.sql) | #23, #27, #29 | 31 ms (28–45) | the saved `position_results` view's `any` rows, found by the `position_results_by_games` index (V16); then two `LATERAL` lookups for each of the 20 leaks shown, and the usual move's loss from `move_losses` (V18) by key lookups |
| [Leaks, filtered](../scripts/queries/leaks-filtered.sql) | #27, #29 | 35 ms (31–41) | blitz: that time control's rows of the view, against the blitz score |
| Dashboard (#25): results + 90 days of ratings + top 3 leaks | #25 | about 46 ms together | three of the queries above (9 + 9 + 28 ms), each with the filters it can use |
| [Replay a game](../scripts/queries/replay-game.sql) | #26, #29 | 4.5 ms (3.7–13) | one game's moves by the primary key `(game_id, ply)`, each joined to its move and position by primary key, and to the evaluations of the positions before and after it (V20) by theirs |
| [Positions to review](../scripts/queries/positions-to-review.sql) | #29 | 5.7 ms (4.9–16) | one game's positions by `(game_id, ply)`, less those in `position_evaluations` |
| [Every leak position](../scripts/queries/every-leak-position.sql) | #80, #29: what the engine analyses and what gets a card | 42 ms (37–57) | the saved `position_results` view's `any` rows for every imported player; one `LATERAL` usual-move lookup per leak (268) by `one_row_per_move` and `game_moves_move_id`, then its loss from `move_losses`. Runs in the background after an import, not on a page |
| [A player's drill cards](../scripts/queries/drill-cards-of-a-player.sql) | #29 | 2.2 ms | the whole `drill_cards` table (79 rows) |
| [A player's cards, for the Drills page](../scripts/queries/drills-of-a-player.sql) | #29 | 18 ms (16–28) | `drill_cards` (79 rows), then the leaks page's two `LATERAL` lookups (newest game and its line) and the usual move with its score, once per card |
| [One card's page](../scripts/queries/a-drill.sql) | #29 | 1.3 ms | the same, for one card by its primary key |
| [Cards due today](../scripts/queries/cards-due-today.sql) | #30 | 0.26 ms | `drill_cards` (79 rows) by the `drill_cards_due` index `(player_id, due_on)` (V21) |
| [Practice streak](../scripts/queries/practice-streak.sql) | #31 | 3.0 ms (2.6–10) | on a year of made-up practice (4,079 answers on 300 days, added in a transaction and rolled back): `drill_answers` by `drill_answers_by_card`, one `row_number()` over the distinct days, then a `GROUP BY` per run |
| [One saved analysis](../scripts/queries/analysis-of-a-position.sql) | #80, for #29's cards | 0.18 ms | `analysed_moves` by its primary key `(position_id, uci)` |
| [Games behind a position](../scripts/queries/games-behind-a-position.sql) | #23 | 18 ms | after 1.e4 as Black, the busiest Black position (1,143 games): V10 and V11 indexes backwards |
| [Results, filtered](../scripts/queries/results-filtered.sql) | #27 | 4.5 ms | every filter on (blitz, White, 2025); each filter is "off, or matches", so one query serves every combination |
| [Results by opening, filtered](../scripts/queries/results-by-opening-filtered.sql) | #27 | 27 ms | the same filters inside `mine`; finding each game's deepest named position is unchanged (V13) |
| [Daily ratings, filtered](../scripts/queries/daily-ratings-filtered.sql) | #27 | 8 ms | blitz during 2025; colour never applies to a rating |
| [Opening tree, filtered](../scripts/queries/opening-tree-moves-filtered.sql) | #27 | 12–18 ms | the starting position as White, blitz during 2025 |
| [Games behind a position, filtered](../scripts/queries/games-behind-a-position-filtered.sql) | #27 | 18–22 ms | after 1.e4 as Black, blitz during 2025 |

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
| `positions.opening_id` | **added**, V13, partial | Only the named positions: see below |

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

### V13 and V14: naming positions (#20)

Results by opening needs each game's deepest named position. Measured on
3 December 2026 (3,130 games, 159,800 positions):

| Version of the query | Median | Why |
|---|---|---|
| Join every move of my games to `openings` by FEN | 281 ms | Reads all 185,702 `game_moves` rows, then looks up each move and position |
| Start from `openings`, walk the graph backwards | 78 ms, but 65 to 490 ms run to run | Matching `openings.fen` to `positions.fen` reads all 159,800 positions. PostgreSQL splits that read across parallel workers, and starting them on Windows is slow and erratic |
| Same, parallel workers off (a test only) | 50 to 55 ms | Steady, but still reads every position, which grows with each import |
| **V13: `positions.opening_id`, partial index `named_positions`** | **33 ms** | The index holds only the 372 named positions; from there the V10 and V11 indexes reach the 12,646 plies that played into them |

All four return the same 313 rows (same checksum).

**Statistics matter as much as the index.** Straight after V13 the query
took 270 ms and read every table in full: `opening_id` was a new column, so
the planner had no statistics on it and guessed that 159,001 positions were
named. `ANALYZE positions` corrected the guess to 437 (really 372), and the
plan switched to the index. Autovacuum would only have refreshed them after
about 10% of the table changed (V13 changed 372 rows), so V14 runs `ANALYZE`
once.

**The cost**: a trigger looks up each new position's name as it's saved.
Importing the 583-game sample month into an empty test database, alternating
runs with the trigger on and off:

| | Runs (ms per game) | Median |
|---|---|---|
| Trigger off | 40, 54, 54, 42, 59 | 54 ms |
| Trigger on | 65, 62, 53, 68, 54 | 62 ms |

At most about 8 ms a game (the runs overlap a lot): roughly 25 seconds more
for a 3,130-game history.

### V15: saving the results per position (#23)

A leak needs, for every position a player reaches with them to move, their
games and points there. Measured on 3 December 2026 (3,130 games):

| Version | Median | Why |
|---|---|---|
| Work it out from `game_moves` on every visit | 450 ms (up to 1,070 ms) | Reads the 92,828 plies with the player to move, then sorts them, spilling to disk |
| The same with 32 MB of `work_mem` and no nested loops (a test only) | 300 ms | Tuning can't remove the work itself |
| Start from the 928 positions reached 5+ times (a materialized list) | 237 ms | Those are the early positions, reached by hundreds of games each: most of the same rows |
| **V15: `position_results`, refreshed after each import** | **11 ms** (35 ms with the line and usual move for 20 leaks) | The answer is saved; the page reads 80,335 small rows instead of re-deriving them |

Every version returned the same leaks (same checksum).

**The cost**: the view is worked out again after an import adds games.
`REFRESH MATERIALIZED VIEW CONCURRENTLY` took 1.0 and 1.3 s (one run 3.9 s);
a plain `REFRESH` takes 0.4 s but makes pages wait until it's done. An
import of new games already takes minutes, so the concurrent refresh adds a
little to a slow thing and nothing to a fast one. If the app ever had many
players, refreshing everything for one player's import would be the first
thing to change.

### V16: the saved results, per time control (#27)

Filtering leaks by time control meant keeping `position_results` per time
control too. `GROUPING SETS` writes both groupings in one pass: a row per
time control, and an `any` row across them all, so no page adds rows up. The
view doubled, from 80,425 rows to 161,821.

| Finding the leaks (without the `LATERAL` part) | Median |
|---|---|
| V15 view, no filter | 11 ms |
| V16 view, read row by row | about 50 ms (twice the rows, all read to find `games >= 5`) |
| **V16 view with `position_results_by_games (player_id, time_class, games)`** | **2–6 ms**: a range scan to the few hundred rows with 5 games or more |

The whole leaks query, with each leak's line and usual move, stays at
30–45 ms. Dates aren't kept in the view: a range of days needs each game's
own row, which is the work the view exists to save.

## Analysing every leak with Stockfish (#80)

Not a query: the engine's own time. Stockfish 19 searched each of the 268
leak positions 18 half-moves deep for its top 3 moves, and also evaluated
the usual move wherever it wasn't among them (83 positions). It ran on one
background thread while the app served pages.

| | |
|---|---|
| All 268 positions, first run | 22 min 42 s |
| Average per position | 5.1 s |
| Fastest stretch (10 positions) | about 15 s: 1.5 s each |
| The opening position alone (StockfishTest's check) | 1.4 s |

Middlegame positions take longer than the opening position to reach depth
18, and the 83 extra evaluations add a search each. The run's pace also
swung between batches, the same machine noise as the page timings below. It
happens once: after that, an import only analyses new leaks, or leaks whose
usual move changed.

## Judging the usual move: a WITH used twice (#29)

A card goes to a leak whose usual move loses more than 30 centipawns
against Stockfish's best. The `move_losses` view (V18) works that loss out
for every analysed move. Its first version scored the moves in a `WITH` and
joined that `WITH` to itself, for the best move. PostgreSQL works out a
`WITH` used twice in full, once, and can't look into it by key: every-leak
compared each of its 268 leaks with all 887 analysed moves (237,448
comparisons). The second version is a plain join of `analysed_moves` to
itself, with the scoring in a one-line SQL function that PostgreSQL copies
into the query. Now each leak reads a few rows by their keys
(`analysed_moves_pkey`, then `one_move_per_rank`).

| Every leak position (median of 11 runs) | Median |
|---|---|
| Before #29, no loss | 40 ms |
| First `move_losses`, a `WITH` used twice | 64 ms |
| `move_losses` as a plain join | **42 ms** |

Both versions of the view agree: 79 usual moves lose more than 30 centipawns, 189 don't, and
the app made 79 cards (32 as White, 47 as Black).

## Reviewing a game with Stockfish (#29 follow-up)

Opening a game asks Stockfish for the best move in each of its positions,
12 half-moves deep, on the analysis thread. The first game reviewed, 80
moves, took **1.3 s** for its 81 positions. A position is evaluated once,
whatever game reaches it, so the next game of the same player needed only
34 new positions: the openings were done already. The page asks every 3
seconds whether the review is done, and reloads itself when it is.

## Whole pages, and why their timings jump (#28)

Every page request now logs how long the app spends on it
(`RequestTimingFilter`): `GET /players/x/leaks -> 200 in 61.0 ms`. On the dev
machine, 80 requests across five pages gave:

| Page | Usually | Worst |
|---|---|---|
| Results, games, tree | 10 to 60 ms | 650 ms (once) |
| Dashboard, leaks | 55 to 200 ms | 980 ms |

The app's own time matched what the client measured to within a few
milliseconds, so the time is spent inside the app. Narrowing it down:

1. **Not garbage collection:** one 4 ms pause in 20 requests (`jstat`).
2. **Not the app's code:** Flight Recorder took 8 CPU samples in 25
   requests; the request threads were waiting on the database's socket. Most
   waits were 20 to 90 ms, the slow ones 400 to 957 ms.
3. **Not the query plan:** run as a prepared statement, with the planner's
   general plan or its specific one, the leaks query took 28 ms. No JIT (its
   cost, 8,163, is far below `jit_above_cost`).
4. **The machine:** psql ran the leaks query 12 times back to back at a
   steady 21 ms. With a 150 ms pause before each of 25 runs, as page
   requests have, it took 45 to 116 ms, with spikes of 771, 887 and 1,013 ms.

The pauses let the machine turn to other work, and getting the CPU back is
slow: the power plan is Balanced, and OneDrive's sync service had used 8.7
hours of CPU, more than any other process. Pages with the heaviest query
(leaks, and the dashboard's top three) show it most. No code change fixes
that; on a quiet server the timings in the table above hold.

## Correction

Sprint 2's notes on #24 said `moves.from_position_id` had no index and
blamed it for slow deletes of positions. It's covered by `one_row_per_move`
(see above); it was `to_position_id` that wasn't. The app never deletes
positions, so that slowness never affected it.
