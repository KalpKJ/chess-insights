# Lesson 25: grouping sets, and an index for a range

The last part of #27 filters the leaks. Leaks don't read your games directly:
they read `position_results`, the summary saved ahead of time (lesson 19). A
filter can only work on what the summary keeps, so the summary had to change
first.

## What the summary must keep

Before, one row per (player, colour, position). To filter by time control it
needs one row per (player, colour, **time control**, position). But a page
with *no* time-control filter still needs the totals across all time
controls. Two options:

1. Keep only the per-time-control rows, and add them up (`sum … GROUP BY`)
   whenever there's no filter: work on every page view.
2. Keep both, so every page reads rows that are ready.

The summary exists to avoid page-time work, so V16 keeps both, in one pass,
with **`GROUPING SETS`**:

```sql
SELECT player_id, color, COALESCE(time_class, 'any') AS time_class, position_id,
       count(*) AS games, sum(points) AS points
FROM visits
GROUP BY GROUPING SETS ((player_id, color, time_class, position_id),
                        (player_id, color, position_id));
```

`GROUPING SETS` is several `GROUP BY`s at once, their results stacked. The
second grouping leaves `time_class` out, so in those rows it comes out
`NULL`; `COALESCE(time_class, 'any')` turns that into a word. Its relatives:

| | Groups by |
|---|---|
| `GROUP BY a, b` | (a, b) |
| `GROUPING SETS ((a, b), (a))` | (a, b), then (a) |
| `ROLLUP (a, b)` | (a, b), (a), () |
| `CUBE (a, b)` | (a, b), (a), (b), () |

Why 'any' and not just `NULL`? The UNIQUE index that lets the view be
refreshed `CONCURRENTLY` (lesson 19) must cover every row, and in a UNIQUE
index two `NULL`s don't count as equal. A real value keeps every row unique.

A materialized view's query can't be edited, so V16 drops the view and makes
it again. Nothing is lost: it holds a saved result, not data of its own.

## The query reads one kind of row

```sql
WHERE pr.player_id = …
  AND pr.time_class = COALESCE(CAST(? AS text), 'any')
```

No filter: the `any` rows. Blitz: the `blitz` rows. And the score each leak
is compared with is your score **in that time control**: with blitz chosen,
a leak is a position where you do worse than your usual blitz.

The mutation check shows why this line matters: without it, the `any` rows
and the per-time-control rows are read together and every count doubles.
Seven leak tests failed at once.

## Twice the rows, and an index for a range

The view doubled, from 80,425 rows to 161,821, and finding the leaks slowed
from 11 ms to about 50 ms. The plan showed why: to find the few hundred rows
with `games >= 5` it read all 161,821.

An index can find a **range** as well as one value. `games >= 5` is a range:

```sql
CREATE INDEX position_results_by_games ON position_results (player_id, time_class, games);
```

With player and time control fixed (`=`) and `games` as the last column, the
index jumps to the first row with 5 games and reads on from there: 334 rows
for blitz instead of 161,821. **2–6 ms**, faster than before the change. This extends
lesson 13's first-column rule: put the columns compared with `=` first, and
the one compared with a range last.

The migration ends with `ANALYZE position_results`, the rule from the
Sprint 3 retro, so the planner knows the view's shape straight away.

## Why not dates

Keeping dates would mean a row per game, which is the very work the summary
exists to save. So the leaks page doesn't offer dates (the filter bar's new
`dates` switch hides them), says why, and ignores a date in the address
(`Filters.withoutDates()`).

## On your data

| Filter | Leaks | Most costly |
|---|---|---|
| none | 268 | 1. e4, as Black: 1,145 games, 49.2% against your usual 50.2% |
| blitz | 183 | the Philidor as White: 84 games, 41.1% against your blitz-as-White 50.0% |
| rapid | 70 | 1. e4, as Black: 375 games |
| blitz, White | 64 | the Philidor again |

Unfiltered, the leaks are the same 268 as before V16: the `any` rows give the
same answer the old view did. Filtering by time control shows something the
unfiltered list hid: in blitz, the Philidor (1.e4 e5 2.Nf3 d6) is your most
costly position as White.

## How it was built

| Commit | Step |
|---|---|
| `test: expect leaks to follow the time control and colour, from a summary kept per time control` | Red: 5 new test cases |
| `feat: keep each player's results per position for each time control, and for all` | V16 |
| `feat: find leaks within one time control and colour, against that score` | The query |
| `feat: filter the leaks page by time control and colour, and say why not by date` | Green: 350 tests |
| `docs: record V16's per-time-control results, and time the filtered leaks` | 30–45 ms in all |

That finishes #27: every insight page now takes the filters it can.

## Your turn

The Philidor showed up only once leaks were filtered to blitz. Open your
leaks with rapid, then with blitz, and compare the top five. Which leak
appears in one time control but not the other, and what might that say about
playing fast?
