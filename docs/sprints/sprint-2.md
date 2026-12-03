# Sprint 2: Import

**Dates:** 30 November – 7 December 2026 (closed early, on 2 December)
**Goal:** type a Chess.com username and get every game stored, with its
positions and moves.

## Review: what shipped

| Issue | What | Pull request |
|---|---|---|
| #16 | A polite Chess.com client: User-Agent, retries on 429, clear errors | #46 |
| #41 | Reading a game's PGN into moves and positions (chesslib) | #47 |
| #42 | Saving a game with its players, positions and moves, all or nothing | #48 |
| #43 | The import service: the rules (skip, translate, carry on after a bad game) | #49 |
| #44 | The import page: a form, Post/Redirect/Get, plain messages | #50 |
| #18 | The import summary, and game totals on the home page | #51 |
| #17 | The story the five pieces add up to | (closed by #41–#44) |

Also: the sprint 1 review (#45) and lessons 7 to 12.

**The sprint goal was met on real data.** Kalp imported their own history
through the page: **3,130 games**. Importing again added nothing and
reported 3,130 already stored, 10 skipped (aborted games and variants) and
0 failed.

### Numbers at the end of the sprint

| | Sprint 0 | Sprint 1 | Sprint 2 |
|---|---|---|---|
| Tests | 5 | 69 | 146 |
| Largest pull request (lines added) | | 8,269 (mostly data) | 838 |
| CI runs, all green | 6 | 12 more (18) | 14 more (32) |
| Games in the real database | 0 | 0 | 3,130 |

**Not done:** #11, the lesson 1 exercise. Kalp took it out of the sprint
on 2 December; it's back in the backlog for when they want it.

## Retro

**Went well**

- **Small pull requests.** The Sprint 1 retro asked for the import to be
  split up. It became six pull requests of 539 to 838 lines, each with one
  job, its own tests and its own lesson, instead of one huge one.
- **Interfaces made every piece testable on its own.** `ChessComClient`,
  `PgnReader`, `GameRepository` and `GameImporter` meant the service was
  tested with a stub and a fake in half a second, and the page with a stub,
  while the real pieces had tests of their own.
- **Real data caught what tests didn't.** The 587 sample games showed that
  an aborted game's PGN claims a draw (so the rules use the players' result
  codes), and cross-checked 583 of 583 results. The browser showed the
  session id leaking into the address. The first live import showed
  `3130` without a comma. Each became a failing test, then a fix.
- **Mutation checks.** Breaking the code on purpose (removing the aborted
  rule, removing `strip()`) broke exactly the test meant to catch it.

**To improve**

- **A long import gives no feedback.** At about 0.1 s a game, 3,130 games
  take roughly five minutes, and the page shows nothing until the end.
  Now a story: #52.
- **Saving is slow.** Most of that 0.1 s is per-row foreign-key checks,
  and two foreign keys have no index (measured, noted on #24).
- **#11 slipped again.** Planned first, but never started. Rather than
  carry it a third time, it's in the backlog until Kalp picks it up.
- **The guide drifts between reviews.** Updated again in this review, as
  agreed.

**Actions for Sprint 3**

- Start Sprint 3 with #24: measure, then add indexes. Insight queries over
  3,130 games are where indexes will show, and saving should get faster
  too.
- Keep the import's size: one small pull request per story, each with its
  lesson.
- Decide in sprint planning whether #52 (import progress) goes into Sprint 3
  or waits.
