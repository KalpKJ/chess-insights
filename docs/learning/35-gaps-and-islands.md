# Lesson 35: a streak, by gaps and islands

#31 asks how many days in a row you've practised. "Days in a row" is a
classic SQL puzzle called **gaps and islands**: the days you practised are
islands, the days you didn't are gaps, and you want each island's length.

## The trick: a day minus its row number

Number the practice days in order and subtract the number from the date:

| day | row_number | day − row_number |
|---|---|---|
| 1 Dec | 1 | 30 Nov |
| 2 Dec | 2 | 30 Nov |
| 3 Dec | 3 | 30 Nov |
| 7 Dec | 4 | **3 Dec** |
| 8 Dec | 5 | **3 Dec** |

Within a run, the day and the row number both go up by one, so the
difference stays the same. After a gap the day jumps but the row number
doesn't, so the difference changes. That difference names the island:
`GROUP BY` it, and `count(*)` is the run's length.

```sql
WITH days AS (
    SELECT DISTINCT (a.answered_at AT TIME ZONE ?)::date AS day ...
)
, islands AS (
    SELECT day, day - CAST(row_number() OVER (ORDER BY day) AS integer) AS island
    FROM days
)
, runs AS (
    SELECT max(day) AS last_day, count(*) AS length
    FROM islands
    GROUP BY island
)
SELECT COALESCE(max(length) FILTER (WHERE last_day >= CAST(? AS date) - 1), 0) AS current,
       COALESCE(max(length), 0) AS longest
FROM runs
```

Three details matter:

- **`DISTINCT`:** ten answers on one day are still one day.
- **`AT TIME ZONE`:** answers are saved in UTC, but your day is local.
  An answer at 03:00 UTC on the 10th belongs to the evening of the 9th in
  Chicago (`countsLocalDays` tests exactly that).
- **"Current" reaches today or yesterday.** If you haven't practised yet
  today, yesterday's streak still stands. Miss a whole day and the last
  run ends before yesterday, so the current streak is 0. `FILTER (WHERE ...)`
  keeps only the run that qualifies. Only one can: yesterday and today
  would be in the same run.

## Timed on a year of practice

You've answered 11 cards so far, which is too few to time. So the timing
adds a year of made-up practice (4,079 answers on 300 days, with regular
gaps) **inside a transaction**, runs the query 11 times, and rolls back:

```sql
BEGIN;
INSERT INTO drill_answers ... FROM generate_series(0, 364) d ...;
EXPLAIN ANALYZE ...;   -- ×11
ROLLBACK;              -- your real answers are untouched
```

Median: **3.0 ms**, against a budget of 100.

## One interface for the dashboard

The dashboard (insights) shows the due count (#30) and now the streak,
both of which belong to the drills package. Insights may not depend on
drills (drills depends on insights), so insights declares what it needs:

```java
public interface Practice {
    int countDueToday(String username);
    Streak streak(String username);
}
```

`DrillScheduler` implements it. This is the dependency inversion
principle (the D in SOLID): the dashboard depends on an interface it owns,
and the drills package plugs into it. The interface was `DueDrills` in
#30; it's renamed now that it does more than count due cards.

## Try it

Run [practice-streak.sql](../../scripts/queries/practice-streak.sql), then
change the `SELECT` at the end to `SELECT * FROM islands;` and look at the
island values for your days.
