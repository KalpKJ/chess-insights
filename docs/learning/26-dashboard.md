# Lesson 26: the dashboard, reusing what's there

#25 turns your player page into a dashboard: your score with each colour, a
small rating trend per time control over the last 90 days, and your three
most costly leaks, each linking to its full page. Almost nothing here is new
SQL. The lesson is how much a page can do by **reusing** the queries and
pieces that already exist.

## First, a move: which package owns the page?

The player page lived in `players`. A dashboard needs results, ratings and
leaks, which live in `insights`. But `insights` already depends on `players`
(every insight page asks `ImportedPlayerRepository` for the player). If
`players` now depended on `insights` as well, the two packages would depend
on each other: a **cycle**, where neither can change without the other.

So the first commit is a refactor: the controller moved to `insights` as
`DashboardController`, and its eight tests moved with it, unchanged and still
passing. The arrow goes one way: insights → players.

## Three queries, each with the filters it can use

```java
List<ColourScore> scores = ColourScore.of(results.resultsOf(username, filters));
… ratings.dailyRatingsOf(username, zone, window) …
… leaks.leaksOf(username, TOP_LEAKS, filters.withoutDates()) …
```

| Part | Reuses | Filters it takes |
|---|---|---|
| Results | #19's results query | all four |
| Rating trend | #21's daily ratings | time control and dates (no colour, as on the rating page) |
| Top leaks | #23's leaks, limit 3 | time control and colour (no dates, as on the leaks page) |

Together they take about 46 ms (9 + 9 + 28), well inside the 100 ms budget.

### The score per colour, in Java

The results query already gives one row per (colour, time control). The
dashboard wants one per colour, so `ColourScore.of` adds the rows up. It's a
`Tally` (lesson 20), so the score, the percentages and the "few games" mark
(lesson 21) come with it for free. No new SQL for a sum the rows already
contain.

### "The last 90 days", with a clock you can stop

With no dates chosen, the trend covers the last 90 days, today included:

```java
LocalDate today = LocalDate.ofInstant(clock.instant(), zone);
window = new Filters(window.timeClass(), null, today.minusDays(TREND_DAYS - 1), null);
```

"Today" comes from the injected `Clock` (lesson 14), so the test stops it at
2 December and can check the exact first day: 4 September. With dates chosen,
the trend uses those instead. With the window dropped on purpose (the
mutation check), exactly that test failed.

## A sparkline

A **sparkline** is a word-sized chart: a line with no axes, there to show a
shape ("going up", "flat") rather than values. Edward Tufte named them. Its
numbers go in words beside it:

> Blitz: from 628 to 682, up 54

`Sparkline` works out the line in a 160 × 40 box the same way `RatingChart`
does (lesson 16): days left to right, the highest rating at the top, unit
tested without a browser. Two edge cases have tests: one day (a short level
line, so there's something to see) and a rating that never changed (a flat
line across the middle, not a division by zero).

The SVG carries `role="img"` and an `aria-label` with the same sentence, so a
screen reader says what the line shows.

## Cards that become a column

```css
.dashboard {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 17rem), 1fr));
}
```

**CSS grid** with `auto-fit` makes as many columns as fit at 17rem or more
each: two side by side on a laptop, one on a phone, with no media queries.
`min(100%, 17rem)` stops a card being wider than a very narrow screen. At
375 px nothing scrolls sideways.

## Found by looking

- The first screenshot showed the trend as a filled black shape, and two
  trends invisible: the browser was still using the old, cached stylesheet
  (the #28 issue again), so the line had SVG's defaults: filled black, no
  stroke. The page is right once the CSS loads, but `fill="none"` on the line
  itself now keeps it a line even without the stylesheet.
- Timing the whole page (not just its queries) showed requests varying from
  40 ms to over 900 ms, on every page, even the plain results page whose
  query takes 9 ms. The queries are within budget; something on the machine
  stalls requests (OneDrive's sync service had used far more processor time
  than anything else). Measuring request time inside the app, to tell the
  app from the machine, belongs with the design pass (#28).

## How it was built

| Commit | Step |
|---|---|
| `refactor: move the player page into insights, where the dashboard's data lives` | 8 tests moved, unchanged |
| `test: expect the player page to become a dashboard of scores, rating trends and top leaks` | Red: 14 new test cases |
| `feat: add up a player's score by colour, and draw a small rating trend` | `ColourScore`, `Sparkline` |
| `feat: turn the player page into a dashboard of scores, rating trends and top leaks` | Green: 364 tests |
| `fix: keep a rating trend's line unfilled even if the stylesheet doesn't load` | Found by looking |
| `docs: time the dashboard's queries together` | About 46 ms |

## Your turn

Your dashboard says blitz went from 628 to 682 over the last 90 days. Set the
dates to the 90 days before that, and compare. Was the climb steady, or did it
come in one burst? The rating page's full chart, with the same dates, shows
the detail.
