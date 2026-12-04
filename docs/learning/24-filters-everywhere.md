# Lesson 24: the same filters, on three more pages

Part 2 of #27 puts lesson 23's filters on the rating chart, the opening tree
and the games page. The interesting part isn't the SQL (the same four lines
again); it's what changes from page to page, and keeping the filters as you
move around.

## Not every filter fits every page

| Page | Time control | Colour | Dates |
|---|---|---|---|
| Rating over time | ✔ | — a rating is yours whichever colour you had | ✔ |
| Opening tree | ✔ | chosen by the page itself (`?color=`) | ✔ |
| Games behind a position | ✔ | chosen by the page itself | ✔ |

So `Filters` gained one small method:

```java
public Filters withoutColour() {
    return new Filters(timeClass, null, from, to);
}
```

A record never changes, so "without the colour" is a **new** record with
that field set to `null`, the same way lesson 22's `ImportProgress` made a new
value for each step.

The filter bar fragment gained a fourth parameter, `colour`, which hides its
colour drop-down on these pages:

```html
<label th:if="${colour}">Colour …</label>
```

### One name, two jobs, same meaning

The tree and the games page already used `?color=white` to say whose games
they show, and the filters read `?color=` too. Rather than rename one of
them, the pages agree: on these two pages `color` *is* the page's colour, the
filters ignore it (`withoutColour()`), and the bar sends it along as a hidden
field so a filter change doesn't lose it.

## Parameters in the right order

A `?` in SQL is filled by position, so the eight filter values must sit
exactly where `Filters.SQL` sits in each query. In the tree's query they come
between the colour and the position:

```sql
WHERE lower(p.username) = lower(?)   -- 1
  AND pg.color = ?                   -- 2
  …the four filter lines…            -- 3 to 10
…
WHERE m.from_position_id = ?         -- 11
```

`Filters.join` builds that list, spreading any array in its place:

```java
Filters.join(username, color, filters.withoutColour().sqlArgs(zone), positionId)
//  → username, color, tc, tc, color, color, start, start, end, end, positionId
```

`part instanceof Object[] many` is a **pattern match**: it checks the type
and names the converted value in one step (Java 16+).

## Keeping the filters as you move

The tree is a page you walk: every move, every step of the path, the colour
switch and the games link is a link. Each one now ends with the filters:

```html
th:href="@{/players/{username}/tree(username=${name},color=${color},moves=${line.movesThen(move.uci())})} + ${filters.and()}"
```

so choosing blitz once keeps you in blitz all the way down. On your data,
after 1.e4 e5 in blitz, the link to 2.Nf3 was
`…moves=e2e4,e7e5&time=blitz`, and the page it opened still had blitz
selected.

### What htmx swaps must include everything that changes

The first version swapped only the tree's table. But the "Switch to Black"
link sat above it, so after a filter change it still carried the old
filters. The rule: **the swapped region (`#results`) must contain every
element whose content depends on the filters.** It now starts right after
the filter bar.

## Checked

- On your data: the rating page with blitz and 2025 shows one chart, best
  679 on 22 July 2025, and offers no colour.
- In the tree, every link kept `time=blitz` after it was chosen; the filter
  form kept the colour and the position as hidden fields.
- Timings, filtered (blitz during 2025): ratings 8 ms, tree 12–18 ms, games
  18–22 ms.
- **Mutation check:** passing `Filters.NONE` instead of the real filters to the
  tree's query failed exactly `countsOnlyGamesOfTheChosenTimeControl`.

## How it was built

| Commit | Step |
|---|---|
| `test: expect the rating chart, the opening tree and the games page to follow the filters` | Red: 8 new test cases |
| `feat: drop just the colour from the filters, and join a query's parameters around them` | `withoutColour`, `join` |
| `feat: apply the filters to the ratings, tree and games queries` | The SQL |
| `feat: filter the rating chart, the opening tree and the games page, keeping filters in every link` | Green: 345 tests |
| `docs: time the filtered ratings, tree and games queries` | All under 25 ms |

## Your turn

Open the tree as White, choose rapid, and follow your most played line four
moves deep. Then switch the time control to blitz without leaving the
position. Is your most played move the same in both? Where do your rapid and
blitz habits split?
