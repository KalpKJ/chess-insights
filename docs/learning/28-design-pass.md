# 28: The design pass

Story #28 is a pass over every page: one set of colours and fonts, dark mode,
phones, focus and headings, and an accessibility score. Before the look, two
notes left on the story during the sprint.

## Part 1: stale stylesheets, and slow pages

### A file's address names its content

A browser keeps a copy of `/css/app.css` and may not ask for it again, so
after a change some pages showed the old look until a hard reload. Real
visitors would see that after every update.

The fix is to put a hash of the file's content in its address:
`/css/app-1056ad06….css`. Change one byte and the address changes, so the
browser has never seen it and fetches it. An address that never changes its
content can be kept for a year. Spring does both with three settings:

```properties
spring.web.resources.chain.strategy.content.enabled=true
spring.web.resources.chain.strategy.content.paths=/**
spring.web.resources.cache.cachecontrol.max-age=365d
```

and the pages link through Thymeleaf, which fills in the hash:

```html
<link rel="stylesheet" th:href="@{/css/app.css}">
<script th:src="@{/js/htmx.min.js}" defer></script>
```

A plain `href="/css/app.css"` would still work but miss the hash, so
`StaticLinksTest` reads every template and fails if one does that.

### Measuring a whole page

`RequestTimingFilter` wraps every request and logs the app's own time:

```
GET /players/Kalp1610/leaks -> 200 in 61.0 ms
```

It takes its clock and its log as constructor arguments (`LongSupplier`,
`Consumer<String>`), so its test hands it a fake clock and a list, with no
Spring and no waiting. Static files are left out, or the log would be mostly
them.

Then the hunt (the details and numbers are in `docs/performance.md`):

1. The app's time matched the client's, so nothing outside the app was slow.
2. `jstat` showed no garbage collection to speak of.
3. Flight Recorder showed the threads waiting on the database, not working.
4. The database ran the query in 21 ms back to back, but with a pause
   between runs it spiked to a second, without the app involved at all.

So the slowness was the machine: between requests it turns to other work
(OneDrive's sync had used 8.7 hours of CPU), and getting back is slow. The
lesson is the method: **measure at each layer until the time disappears**,
and each tool rules out one suspect.

| Commit | Step |
|---|---|
| `test: expect versioned static files and a timing for each page` | Red |
| `feat: version static files by their content so browsers never keep a stale copy` | Green |
| `feat: log how long the app spends on each page` | Green: 396 tests |

## Part 2: one set of colours, and dark mode

### Every colour from a variable

The stylesheet already started with variables, but a few colours had crept
in as literals: the text box's `#fff`, and the board's squares and pieces in
`replay.css`. Each now has a variable (`--surface`, `--board-light`,
`--piece-white` …) declared at the top of `app.css`.

`StylesheetTokensTest` keeps it that way: it removes the comments and every
`:root { … }` block from each stylesheet, then fails on anything left that
names a colour (`#…`, `rgb(…)`, `hsl(…)`), a font other than `var(--font)`,
or a variable with a built-in fallback (`var(--x, #ccc)`, which hides a
missing variable).

Its first version caught a false alarm: `font-family: var(--font)` matched
`font-family:\s*(?!var\()`, because `\s*` can match nothing and leave the
space for the look-ahead to see. Moving the space inside the look-ahead,
`font-family:(?!\s*var\()`, fixed it. A red test that fails for the wrong
reason is worth reading before committing.

### Dark mode is a second set of values

Because everything reads the variables, dark mode only declares them again:

```css
:root { color-scheme: light dark; --paper: #f6f3ec; --ink: #1d1b18; … }

@media (prefers-color-scheme: dark) {
  :root { --paper: #191816; --ink: #ece7dd; … }
}
```

`color-scheme: light dark` tells the browser to draw its own parts (date
pickers, scroll bars, the select's list) to match. The dark colours are
chosen, not inverted, and each was checked:

| Pair | Light | Dark | Needs |
|---|---|---|---|
| Text on paper | 15.5:1 | 14.4:1 | 4.5:1 |
| Muted text on paper | 5.1:1 | 7.0:1 | 4.5:1 |
| Error on paper | 6.8:1 | 7.3:1 | 4.5:1 |
| Chart line on paper | 3.7:1 | 7.6:1 | 3:1 (not text) |

The board keeps its wood colours in both themes, and the pieces stay white
and black: a chess board's colours carry meaning.

### Focus, headings, phones

- **Focus:** the outline now covers selects, `<summary>` and anything with a
  `tabindex`, not just links, inputs and buttons.
- **Headings:** every page already had one `<h1>` and `<h2>`s below it.
- **Phones:** at 375 px wide, all 12 kinds of page fit with nothing scrolling
  sideways. A script loaded each into a 375 px frame and compared its
  `scrollWidth`.

### The accessibility score

Lighthouse's accessibility audit, three runs per page (the median is the
score the story asks for):

| Page | Runs |
|---|---|
| Home, import, dashboard, results, ratings, openings, tree, leaks, games | 100, 100, 100 |
| Replay (two games) | 99 at first; 100, 100, 100 after the fix |

The one finding: `<figcaption role="status">`. A figure's caption may not
take the "status" role. The announcement moved to a span inside it,
`<figcaption><span role="status">…</span></figcaption>`, so screen readers
still hear the position.

Lighthouse refuses to audit a page that answers 404, and the three
not-found pages rightly do. For those, a short script ran axe-core (the
engine Lighthouse uses) through headless Chromium: no violations. The same
script ran every page in dark mode, which Lighthouse doesn't emulate: no
violations there either.

| Commit | Step |
|---|---|
| `test: expect every colour and font from a variable, and a dark theme` | Red |
| `feat: a dark theme, focus on every control, and every colour from a variable` | Green |
| `test: expect the replay's status inside its caption, not on it` | Red |
| `fix: announce the replay's position from a span inside its caption` | Green: 399 tests |
