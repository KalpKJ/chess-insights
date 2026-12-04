# Lesson 23: filters, in the address and in the SQL

#27 lets you narrow a page to one time control, one colour and a range of
dates: say, your blitz as White during 2025. It's three pull requests (one
per job, the Sprint 3 retro's action); this first one builds the filters
themselves and puts them on the results and openings pages. The tree, the
games and the rating chart come next, then the leaks.

## The filters live in the address

```
/players/Kalp1610/results?time=blitz&color=white&from=2025-01-01&to=2025-12-31
```

Because they're in the address, a filtered page can be bookmarked, sent to
someone, reloaded, or opened with JavaScript turned off, and it always shows
the same thing. The page's state is the address.

## One record, read leniently

```java
public record Filters(String timeClass, String color, LocalDate from, LocalDate to) {
    public static final Filters NONE = new Filters(null, null, null, null);
    ...
}
```

Each filter is either a value or `null` (off). `Filters.parse` reads the
address's text and **ignores what it doesn't know**: `time=hyperbullet`,
`color=green` and `from=yesterday` all become "off", so a mistyped address
shows a page instead of an error. Time control and colour are checked
against fixed lists, which also means they're safe to put back into links
without escaping.

### Handing it to every controller

Each filtered page needs the same four values. Instead of four
`@RequestParam`s in every controller, a **`HandlerMethodArgumentResolver`**
teaches Spring how to make a `Filters`:

```java
class FiltersArgumentResolver implements HandlerMethodArgumentResolver {

    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Filters.class;
    }

    public Filters resolveArgument(..., NativeWebRequest request, ...) {
        return Filters.parse(request.getParameter("time"), request.getParameter("color"),
                request.getParameter("from"), request.getParameter("to"));
    }
}
```

Now a controller just asks for one:

```java
ModelAndView results(@PathVariable String username, Filters filters) {
```

This is the third option lesson 20 mentioned (and didn't pick) for the player
lookup. Here it fits: reading the filters can't fail, so there's no error to
hide.

## In the SQL: "off, or matches"

Four filters, each on or off, make 16 combinations. Writing 16 queries, or
gluing SQL together with `if`s, would be a mess. Instead each filter is one
line that's always there:

```sql
AND (CAST(? AS text) IS NULL OR pg.time_class = ?)
AND (CAST(? AS text) IS NULL OR pg.color = ?)
AND (CAST(? AS timestamptz) IS NULL OR pg.ended_at >= ?)
AND (CAST(? AS timestamptz) IS NULL OR pg.ended_at < ?)
```

Each value is passed twice. When a filter is off, it's `NULL`, `NULL IS NULL`
is true, and the line lets everything through. When it's on, the first half
is false and the second does the filtering. The `CAST` tells PostgreSQL the
parameter's type, which it can't guess from `? IS NULL` alone.

The four lines are written once, as `Filters.SQL`, and each query puts them
in its `WHERE` (`"""...%s...""".formatted(Filters.SQL)`). That's fixed text
from the code, not anything a user typed: the values still travel as `?`
parameters.

### Days, where you are

"From 1 October to 31 October" means your days, not UTC's: a game at 9 pm in
Winnipeg on 31 October is already 1 November in UTC. So the days become
moments in your time zone:

- `from` → midnight at the start of that day, where you are;
- `to` → midnight at the start of the **next** day, and the query says
  `ended_at < that`, so the whole last day is included.

The unit test pins it: in Winnipeg (5 hours behind UTC in October), "to
31 October" becomes `2026-11-01T05:00Z`. With `.plusDays(1)` removed on
purpose, exactly that test and the repository's date test failed.

## The filter bar, and htmx

The bar is a plain `GET` form, so with JavaScript off, "Apply" loads the
page for the chosen filters. With htmx, any change does it without a full
reload:

```html
<form method="get" action="/players/Kalp1610/results"
      hx-get="/players/Kalp1610/results" hx-trigger="change"
      hx-select="#results" hx-target="#results" hx-swap="outerHTML"
      hx-push-url="true">
```

| Attribute | Does |
|---|---|
| `hx-get` | Fetch this address, with the form's fields as `?time=…&color=…` |
| `hx-trigger="change"` | …whenever any field changes |
| `hx-select="#results"` | Keep only the `#results` part of the page that comes back |
| `hx-target="#results"` | …and put it in place of this page's `#results` |
| `hx-push-url="true"` | Show the new address, so it can be bookmarked |

`hx-select` is the trick that keeps the server simple: it sends the whole
page as always, and htmx takes the part it needs. Lesson 22's import page
used a fragment instead (`"import :: progress"`), because it asked every two
seconds; here a click asks once.

### Keeping one in the other

The openings page has a sort as well as filters, and each must survive a
change to the other:

- **The sort links carry the filters.** `Filters.and()` writes them as
  `&time=blitz`, added after the link Thymeleaf builds:
  `@{/players/{u}/openings(username=…, sort='score')} + ${filters.and()}`.
  (Thymeleaf would write an off filter as `time=`, so the code builds the
  query itself and leaves the off ones out.)
- **The form carries the sort**, as a hidden field.

## Checked

- In the browser: choosing blitz, White and 2025 replaced only the results,
  the page itself stayed (a marker set in it was still there), and the
  address became `?time=blitz&color=white&from=2025-01-01&to=2025-12-31`.
- On your data: 279 blitz games as White in 2025, 53.6%, the same as the SQL
  run by hand.
- Timings, with every filter on: results 4.5 ms, openings 27 ms (in
  `docs/performance.md`).

## How it was built

| Commit | Step |
|---|---|
| `test: expect results to follow the filters in the address` | Red: 20 new test cases |
| `feat: read time control, colour and dates from the address, leniently` | `Filters`, the resolver |
| `feat: apply the filters to the results and openings queries` | `Filters.SQL` in both queries |
| `feat: a filter bar on the results and openings pages, swapped in by htmx` | Green: 337 tests |
| `docs: time the filtered results and openings queries` | 4.5 ms, 27 ms |

## Your turn

Open your results page, choose rapid, then change the dates a year at a
time (2023, 2024, 2025). Did your rapid score with White get better? Then
look at the address after each change: what would you send someone so they
see exactly that table?
