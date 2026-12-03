# Lesson 12: the import summary and the home page totals

Two small additions finish the import story (#18):

- After an import, the page shows **everything** that happened: added,
  already stored, skipped, failed, and each failed game with a link and the
  reason.
- The home page shows **how many games** are stored and **when the latest
  one ended**.

## A new repository for one question

The home page already asks the database one thing (`DatabaseInfoRepository`:
name, version, time). The totals are a different question about different
data, so they get their own small repository in the `games` package, rather
than being squeezed into `DatabaseInfo`:

```java
public record GameTotals(long games, Instant latestEndedAt) { }

public interface GameTotalsRepository {
    GameTotals fetch();
}
```

That's the **I** in SOLID (Interface Segregation): many small interfaces,
each with one job, rather than one big one everybody depends on. It also
keeps `DatabaseInfo` free for your exercise, #11.

### The SQL

```sql
SELECT count(*)      AS games,
       max(ended_at) AS latest_ended_at
FROM games
```

- `count(*)` and `max(...)` are **aggregate functions**: they turn many rows
  into one value.
- An aggregate **without** `GROUP BY` always returns **exactly one row**,
  even on an empty table. Then `count(*)` is `0` and `max(ended_at)` is
  `NULL` (there's no latest of nothing). That's why `queryForObject`, which
  insists on exactly one row, is safe here.
- `ended_at` is a `timestamptz`: a moment in time. Java reads it as an
  `OffsetDateTime` and keeps it as an `Instant`, a moment with no time zone
  attached. The time zone is only chosen when it's shown (below).

The `NULL` becomes Java's `null`:

```java
OffsetDateTime latest = row.getObject("latest_ended_at", OffsetDateTime.class);
return new GameTotals(row.getLong("games"), latest == null ? null : latest.toInstant());
```

### Testing it against a known state

`JdbcGameTotalsRepositoryTest` needs to know exactly which games exist, so
each test starts with:

```java
jdbc.update("DELETE FROM games");
```

That looks drastic, but `@JdbcTest` runs each test in a transaction that's
**rolled back** at the end (lesson 2), so the delete only lasts for that
one test. The three tests: no games (`0` and `null`), three games (`3`), and
the latest of three games stored **out of order**, so a `max` that wrongly
picked the last row inserted would be caught.

## The home page

```html
<th:block th:if="${totals.games() > 0}">
  <p class="total"
     th:text="${totals.games() == 1 ? '1 game' : #numbers.formatInteger(totals.games(), 1, 'COMMA') + ' games'}">3,130 games</p>
  <p>Latest game:
    <span th:text="${#temporals.format(totals.latestEndedAt(), 'd MMMM yyyy')}">15 November 2026</span>.</p>
</th:block>
<p th:unless="${totals.games() > 0}">No games yet. <a href="/import">Import games</a> from Chess.com.</p>
```

- `th:block` is a Thymeleaf-only element: it groups the two paragraphs
  under one `th:if` and leaves no tag of its own in the page.
- `th:unless` is the opposite of `th:if`. An **empty state** (what the page
  says when there's nothing yet) should point to the next step, so it links
  to the import page.
- `#numbers.formatInteger(n, 1, 'COMMA')` writes `3130` as `3,130`. The `1`
  is the smallest number of digits to show.
- `#temporals.format(instant, 'd MMMM yyyy')` writes the moment as a date,
  in the **server's** time zone. `d` is the day, `MMMM` the month's full
  name, `yyyy` the year.

### A test that passes in every time zone

```java
// Noon UTC is the same date in every time zone from -11 to +11.
totals.willReturn(new GameTotals(583, Instant.parse("2026-11-15T12:00:00Z")));
```

Your laptop is on Central time; GitHub's CI machines are on UTC. A game
that ended at 23:00 UTC is on the next day for some people and the same
day for others, so a test using it could pass on one machine and fail on
another. Noon UTC avoids that.

The stub for the totals can change its answer (`willReturn`), so one test
class covers "some games", "one game" and "no games". Spring keeps one stub
for the whole class, so a `@BeforeEach` sets the default answer back before
every test.

## The full breakdown

```html
<dl class="facts">
  <dt>Added</dt>          <dd ...>0</dd>
  <dt>Already stored</dt> <dd ...>3,130</dd>
  <dt>Skipped</dt>        <dd ...>10 (aborted games and chess variants)</dd>
  <dt>Failed</dt>         <dd ...>0</dd>
</dl>

<ul class="failures">
  <li th:each="failure : ${summary.failures()}"> ... </li>
</ul>
```

- `<dl>` is a **description list**: `<dt>` is a term, `<dd>` its value. It's
  the right element for label/value pairs, and screen readers announce it
  as a list of pairs.
- `th:each="failure : ${summary.failures()}"` repeats the `<li>` once per
  failed game, like Java's `for (FailedGame failure : summary.failures())`.

### A link only to chess.com

Each failed game links to its page on Chess.com. But the address comes from
**Chess.com's data**, not from this app. If it were ever something like
`javascript:alert(1)`, a link would **run script** when clicked, and
escaping doesn't help: there's nothing to escape in it. So the template only
makes a link when the address starts with `https://www.chess.com/`, and
otherwise shows it as plain text:

```html
<a th:if="${#strings.startsWith(failure.url(), 'https://www.chess.com/')}"
   th:href="${failure.url()}" th:text="${failure.url()}">...</a>
<code th:unless="${#strings.startsWith(failure.url(), 'https://www.chess.com/')}"
      th:text="${failure.url()}">address</code>
```

This is an **allow list**: say what's allowed, and refuse everything else.
That's safer than a **block list** ("refuse `javascript:`"), which misses
whatever nobody thought of (`JavaScript:`, `data:`, ...). The test
`linksOnlyToChessComAddresses` failed before the guard, then passed.

## On real data

You did your first live import: 3,130 of your games. Importing again
afterwards gave a real breakdown:

```
Added            0
Already stored   3,130
Skipped          10 (aborted games and chess variants)
Failed           0
```

Seeing those numbers on the page is how the thousands grouping was found:
both pages first showed `3130`. Each fix got a failing test first.

## How it was built

| Commit | Step |
|---|---|
| `test: expect an import breakdown and game totals on the home page` | Red |
| `feat: count the stored games and find when the latest ended` | The repository |
| `feat: show the game totals on the home page` | Green for the home page |
| `test: expect only chess.com addresses to become links` | Red: an allow list |
| `feat: show the import's full breakdown and each game that failed` | Green for the import page |
| `feat: style the game count and the failed games list` | CSS |
| `test: expect thousands grouped in the game count` / `fix: ...` | Found on real data |
| `test: expect thousands grouped in the import breakdown` / `fix: ...` | Found on real data |

146 tests in all now.

## Your turn

#11 is yours: show the database's size on the home page. It's the same
shape as this lesson. Write the test first, then add one more value to the
SQL in `JdbcDatabaseInfoRepository` (PostgreSQL's
`pg_size_pretty(pg_database_size(current_database()))` gives text like
`412 MB`), then show it in `home.html`. With 3,130 games in, the number is
now worth looking at.
