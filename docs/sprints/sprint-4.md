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

## Review

(At the end of the sprint.)

## Retro

(At the end of the sprint.)
