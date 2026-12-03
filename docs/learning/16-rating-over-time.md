# Lesson 16: rating over time, window functions and a chart

#21 shows how your rating moved, one chart per time control. It brings the
SQL feature your database course probably saves for last, **window
functions**, and the app's first chart, drawn as SVG with no JavaScript.

## First, what does the stored rating mean?

Each game stores a rating for each player. Is it the rating going **into**
the game, or coming **out** of it? The issue guessed "into". Rather than
trust the guess, the real data was asked, using two window functions you'll
meet properly below:

| Game's outcome | Change from the previous game's rating to this one's | Change from this one to the next |
|---|---|---|
| win | **+8.6** | −0.4 |
| loss | **−8.9** | +0.3 |

The jump lines up with the game itself, so the rating is the one **after**
the game. The guess was wrong; the issue was corrected. That's why "your
rating at the end of a day" is simply the rating stored with that day's last
game.

## Window functions

`GROUP BY` squashes many rows into one per group. A **window function** looks
at a group of rows (its *window*) but **keeps every row**, adding a column
worked out from the window.

```sql
ROW_NUMBER() OVER (PARTITION BY time_class, day
                   ORDER BY ended_at DESC, game_id DESC) AS nth
```

- **`OVER (...)`** marks it as a window function.
- **`PARTITION BY time_class, day`**: the window is every game in the same
  time control on the same day, like a `GROUP BY` that doesn't squash.
- **`ORDER BY ended_at DESC`** inside the window: latest first.
- **`ROW_NUMBER()`** numbers the rows 1, 2, 3… in that order.

So each day's last game gets `nth = 1`, and the outer query keeps exactly
those:

```sql
SELECT time_class, day, rating FROM numbered WHERE nth = 1
```

Why not `WHERE ROW_NUMBER() OVER (...) = 1` directly? Because `WHERE` runs
**before** window functions are worked out (the same reason you can't put
`count(*)` in a `WHERE`). Hence the `WITH ... numbered AS (...)` step first.

`game_id DESC` breaks a tie between two games ending in the same second, so
the answer is always the same. A query whose result depends on luck is a bug
waiting to happen.

The check of the stored rating used two more window functions:
`lag(rating)` (the previous row's rating) and `lead(rating)` (the next
row's), each `OVER (PARTITION BY time_class ORDER BY ended_at)`.

## DISTINCT ON: the top row of each group

For the best rating, PostgreSQL has a shortcut:

```sql
SELECT DISTINCT ON (time_class) time_class, rating, day
FROM mine
ORDER BY time_class, rating DESC, ended_at
```

`DISTINCT ON (time_class)` keeps only the **first** row of each time control,
in the `ORDER BY`'s order: the highest rating and, of equal ones, the
earliest. It's PostgreSQL-only; in standard SQL you'd use `ROW_NUMBER()`
again. The rule is that `ORDER BY` must start with the `DISTINCT ON`
columns, so the speed order (bullet, blitz…) is applied by an outer query.

## Days are local

"A day" depends on where you are: a game at 21:00 in Winnipeg ends at 03:00
the next day in UTC. The query turns each moment into a local date:

```sql
(pg.ended_at AT TIME ZONE ?::text)::date
```

`AT TIME ZONE 'America/Winnipeg'` turns a `timestamptz` (a moment) into that
zone's clock time, and `::date` keeps the day. The zone comes from Java
(`ZoneId.systemDefault()`, the computer's own zone), so the test can pass
two different zones and see the same two games land on one day or two
(`countsDaysInTheGivenTimeZone`).

Both queries take about 15 ms on your 3,130 games.

## The chart

### Choosing the form

- **Change over time** → a line.
- **One chart per time control** (*small multiples*), not four lines on one
  chart: bullet sits near 200 and rapid near 900, so one shared axis would
  flatten every line. Two different scales on one chart is never an option:
  readers can't tell which line belongs to which axis.
- **One line per chart**, so no legend: the heading says what it is.
- **The axis doesn't start at 0.** A bar's length must start at 0, but a
  line shows *change*, and 0 to 900 would squash it flat.

### SVG

SVG is HTML for pictures: shapes as elements.

```html
<svg viewBox="0 0 640 220">
  <line x1="48" x2="584" y1="40" y2="40"/>      <!-- a gridline -->
  <polyline points="48.0,120.5 52.3,118.0 …"/>   <!-- the rating line -->
  <circle cx="584" cy="96" r="4"/>               <!-- the latest day -->
  <text x="592" y="96">659</text>                <!-- its rating -->
</svg>
```

`viewBox` sets the picture's own coordinates (640 × 220); CSS then scales
it to the page's width. In SVG, **y grows downwards**, so a higher rating
needs a smaller y.

### The arithmetic lives in Java

`RatingChart` works out every position, and the template only draws them.
So the geometry is unit tested like any other Java:

```java
// x: where this day falls between the first and last day
LEFT + plotWidth * daysSinceFirst / totalDays

// y: where this rating falls between the axis's top and bottom
TOP + plotHeight * (high - rating) / (high - low)
```

Two tests cover the edge cases: a single day (`totalDays` is 0, so it's
drawn in the middle instead of dividing by zero), and an axis whose ticks
are round numbers. The step is the smallest of 10, 20, 25, 50, 100… that
splits the range into at most 5 parts, and the axis is widened to the round
numbers around the data.

### Without JavaScript

- **Tooltips**: each day has an invisible circle (radius 8, bigger than
  the line, so easy to point at) holding a `<title>`. Browsers show a
  `<title>` as a tooltip, and screen readers read it.
- **A table view**: every chart has "Show as a table" (`<details>`), with
  the same numbers. A chart alone shuts out anyone who can't see it.
- **The line colour** was checked with a palette validator against the
  page's paper colour (contrast, lightness, chroma) rather than chosen by
  eye. It's a CSS variable, `--series-1`.

A hover crosshair needs JavaScript; that comes with HTMX in Sprint 4.

### Found by looking

On your data, bullet said "Best 386" while its chart topped out near 275.
Both were right: 386 was reached mid-day, and the chart shows each day's
closing rating. The words now say "Best 386, after a game on 27 May 2024".
The test changed first.

## How it was built

| Commit | Step |
|---|---|
| `test: expect a rating chart per time control, from each day's last game` | Red: 18 new test cases |
| `feat: read each day's closing rating and the best rating with window functions` | The queries |
| `feat: work out where a rating chart's line, ticks and labels go` | `RatingChart` |
| `feat: draw a rating chart per time control, with a table view` | The page |
| `feat: link the rating page from the player page` | Green: 201 tests |
| `docs: time the rating queries` | ~15 ms each |
| `test: ...` / `fix: say the best rating came after a game, not at the end of a day` | Found on real data |

**Mutation check:** keeping each day's *first* game instead of its last
broke exactly the two day-picking tests.

## Your turn

Write a query with `lag()` that finds your **biggest single-day drop** in
blitz: the day whose closing rating fell furthest below the previous day's.
Start from the `numbered` step above, keep `nth = 1`, then add
`rating - lag(rating) OVER (ORDER BY day)` as a column.
