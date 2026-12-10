# Sprint 4: Pages and look

**Dates:** 3 – 10 December 2026
**Goal:** turn the working insights into pages worth showing people: a
dashboard, filters, a game you can replay, progress while an import runs,
and one consistent, accessible look.

## Planning

### What's in, in order

| Order | Issue | What | Why here |
|---|---|---|---|
| 1 | #63 | One place to find the imported player; one fragment for the results cells | Retro action: tidy before more pages copy the pattern |
| 2 | #65 | Mark scores that come from only a few games | Retro action; a one-place change once #63's fragment exists |
| 3 | #52 | See an import's progress while it runs | Brings HTMX into the app, on the simplest use (polling) |
| 4 | #27 | Filter by time control, colour and dates | HTMX for real; every later page is built with filters in mind |
| 5 | #25 | The dashboard | Re-uses the insight queries and the filters |
| 6 | #26 | Replay a game on a board | A new page with its own drawing; links in from games and leaks |
| 7 | #28 | Design pass: one look, phones, accessibility | Last, as a pass over everything built this sprint |

### Decisions made at planning

- **The board is drawn by the server, as SVG** (Kalp's choice, #26), like the
  rating chart: Unicode pieces, no board library and no licence to check,
  each position its own address, and a few lines of JavaScript only for the
  arrow keys. Sprint 5's drills will re-use it. Rejected: the cm-chessboard
  library (more JavaScript, another dependency); moving #26 to Sprint 5.
- **HTMX is kept in the repository** (Kalp's choice): `htmx.min.js`, about
  50 KB, BSD Zero Clause licence, downloaded once with Kalp's OK when #52
  starts, and listed in `THIRD_PARTY_NOTICES.md`. Rejected: loading it from a
  CDN (every page view would contact a third-party site); no HTMX at all.
- **Leaks filter by colour and time control only** (Kalp's choice, #27).
  The saved summary (`position_results`, V15) gains a `time_class` column
  in a new migration. A date range would mean working leaks out live again
  (~450 ms), so leaks say they don't take one.
- **Small samples are marked, not hidden** (Kalp's choice, #65): every score
  keeps its game count beside it, and one from fewer than 20 games is faded
  with "few games" in words. Rejected: a 95% interval beside each score.
- **#63, how:** a small `ImportedPlayers.require(username)` that throws a
  `PlayerNotImportedException`, and one `@ControllerAdvice` that turns it
  into the 404 page. The pages' tests stay as they are and prove nothing
  changed. (The other options in the issue would also work; this one is the
  least machinery.)
- **#52, how:** the import runs on a background thread; its progress lives
  in memory, keyed by player. Enough for one person on one server; the page
  says so if the app restarted mid-import.

### Hidden scope, checked (retro action)

Each story was read for pages or data it assumes but that don't exist yet:

- #25 needs a compact rating chart: noted in the issue.
- #26 needs a page per game and links into it from the games and leaks
  pages: in its criteria.
- #27's leaks need `time_class` in the saved summary: in its criteria, with
  the migration.
- #52 needs the import to run outside the request: in its criteria.

### Working agreements (from the Sprint 3 retro)

- One pull request per job, aiming under about 1,000 lines. #27 is likely
  three.
- A migration that adds data queries filter on ends with `ANALYZE`.
- Every query stays under 100 ms on the real database, measured and recorded.

### Not in this sprint

- #11, Kalp's exercise: in the backlog until they want it.
- Drills (#29–#31): Sprint 5.

## Review: what shipped

Finished on 10 December, the due date.

| Issue | What | Pull request |
|---|---|---|
| #63 | One place to find the imported player (`ImportedPlayers.require`, one `@ControllerAdvice` for the 404); one fragment for the results cells | #67 |
| #65 | Scores from fewer than 20 games are faded and say "few games" in words; the game count stays beside every score | #68 |
| #52 | The import runs in the background; its page shows progress with htmx polling, and still works without JavaScript | #69 |
| #27 | Filters by time control, colour and dates, kept in the address: results and openings; ratings, tree and games; leaks by time control and colour (V16, ending with `ANALYZE`) | #70, #71, #72 |
| #25 | The dashboard: results per colour, a 90-day rating sparkline per time control, the top three leaks | #73 |
| #26 | Replay a game on a board drawn by the server as SVG, every position its own address, arrow keys; each leak opens a game at that position | #74, #75 |
| #28 | Design pass: static files versioned by their content, each page's time logged, one set of colours from variables, a dark theme, focus on every control | #76, #77 and #78 |

Also: the sprint 4 plan (#66) and lessons 20 to 28.

**The sprint goal was met.** The insights now sit on pages worth showing
people:

- **Phones:** every page type fits a 375 px screen with no sideways scroll.
- **Accessibility:** Lighthouse scores 100 on all ten working page types,
  three runs each. axe-core finds no problems on the three "not found" pages
  or on any page in dark mode.
- **Speed:** every new query is under the 100 ms budget on the real
  database, as recorded in `docs/performance.md`:

| Query | Median |
|---|---|
| Results, filtered (blitz, White, 2025) | 4.5 ms |
| Results by opening, filtered | 27 ms |
| Daily ratings, filtered | 8 ms |
| Opening tree, filtered | 12–18 ms |
| Games behind a position, filtered | 18–22 ms |
| Leaks / leaks filtered by time control | 30–35 ms / 39–45 ms |
| The dashboard's three queries together | about 46 ms |
| Replay a game | 3.6 ms |

The planning decisions held: the board is drawn by the server, as SVG, with
no library; htmx is a file in the repository; leaks filter by colour and time
control but not dates; small samples are marked, not hidden.

### Found by looking, not in the plan

- **Stale stylesheets.** After a CSS change the browser kept its cached
  `app.css`, so a page looked unchanged (#65) or wrong: the dashboard's trend
  drew as a filled black shape (#25). Fixed in #28: each file's address now
  carries a hash of its content, and browsers may keep it for a year.
- **Page timings that jump** from 40 ms to nearly a second, even on the
  9 ms results page. The app now logs its own time for each page. Measured:
  not the queries, not garbage collection, not the query plan. Stalls of
  0.8 to 1 s showed up even in `psql` once its queries were spaced out.
  The cause is the machine: the Balanced power plan, and OneDrive's sync
  service, which had used 8.7 hours of processor time.
- **"Status" on a figure caption isn't allowed.** The replay scored 99
  until the role moved to a `<span>` inside the caption.
- **The player page belonged with the insights**: moved there before the
  dashboard was built on it (a refactor in #73).

### Numbers at the end of the sprint

| | Sprint 0 | Sprint 1 | Sprint 2 | Sprint 3 | Sprint 4 |
|---|---|---|---|---|---|
| Tests | 5 | 69 | 146 | 295 | 399 |
| Migrations | 0 | 9 | 9 | 15 | 16 |
| Largest pull request (lines added) | | 8,269 (mostly data) | 838 | 1,872 | 1,087 |
| CI runs, all green | 6 | 12 more (18) | 14 more (32) | 18 more (50) | 27 more (77) |
| Pages under `/players/{username}` | 0 | 0 | 0 | 7 | 8 |

**Not done:** nothing planned. #11 stays in the backlog.

## Retro

**Went well**

- **One pull request per job** (a Sprint 3 action). Every pull request but
  one was under 870 lines; the three stories too big for one became two or
  three each. Only #74 (the replay, 1,087 lines) passed the aim.
- **Checking stories for hidden scope** (a Sprint 3 action). Every page or
  piece of data a story assumed was found at planning: the compact chart,
  the game page, `time_class` in the saved summary, the background thread.
  Nothing unplanned turned up mid-story this time.
- **The migrations checklist** (a Sprint 3 action). V16 ended with
  `ANALYZE`, and its range index took finding the leaks from about 50 ms to
  2–6 ms.
- **#63 first** paid for itself: every page under `/players/{username}`
  added since, the dashboard and the replay included, finds its player
  through the one lookup.
- **Measuring, then not guessing.** The erratic timings were followed from
  the page to the socket with numbers (jstat, JFR, prepared plans, spaced
  `psql` runs) until only the machine was left.
- **Accessibility measured, not assumed.** Lighthouse and axe ran on every
  page type, in both themes, and the one failure became a test first.

**To improve**

- **A stacked pull request missed `main`.** #77 was built on #76's branch.
  When #76 merged, its branch stayed, so GitHub didn't retarget #77; #77
  merged into the old branch, and #28's second half needed a third pull
  request (#78) to reach `main`.
- **A known problem waited three days.** The stale stylesheet was found in
  #65 but left for #28. Meanwhile it made the dashboard's first screenshot
  wrong, and that cost time.
- **The machine's noise hides the app's speed.** Whole-page times on this
  laptop vary by 20×, so they can't be compared from one day to the next.
  Query medians, measured in `psql` with warm-ups, stay reliable.
- **Long-lived branches conflict on shared files.** The replay branch was
  open three days. It conflicted in `docs/performance.md`, which every story
  adds a row to.
- **Accessibility and phones were checked once, at the end.** They passed,
  but nothing stops a later page from slipping.

**Actions for Sprint 5**

- **Don't stack pull requests.** Merge one before starting the next on top of
  it. If stacking can't be avoided, check the second one's base is `main`
  before merging it. GitHub's "Automatically delete head branches" setting
  makes the retarget happen by itself: Kalp's call whether to turn it on.
- **Fix what gets in the way of checking now**, not in a later story: a
  separate small pull request the same day.
- **Judge speed by query medians**, as now. Read whole-page times from the
  app's own log, and compare them only within one sitting.
- **Merge `main` into a branch that's open for more than a day**, before
  adding to shared files.
- **Definition of Done for pages:** a new or changed page fits a 375 px
  screen and keeps Lighthouse accessibility at 100. Added to
  `CONTRIBUTING.md` and the pull request template.
