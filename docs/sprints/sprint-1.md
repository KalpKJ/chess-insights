# Sprint 1: Database design

**Dates:** 27 November – 4 December 2026 (closed early, on 30 November)
**Goal:** tables, constraints and migrations for games and positions.

## Review: what shipped

| Issue | What | Pull request |
|---|---|---|
| #10 | Project board automations (carried over from Sprint 0) | (settings, no code) |
| #12 | Flyway builds every database from numbered migrations | #36 |
| #13 | `players`, `games` and the `player_games` view | #37 |
| #14 | `positions`, `moves` and `game_moves`: the position graph | #38 |
| #15 | `openings`: 3,865 named openings from the Lichess list, and the `chess_fen` domain | #40 |

Also: the project guide (`docs/guide`, #39) and lessons 3 to 6.

Three design choices were Kalp's, all trade-offs straight from the database
course:

- **#13:** both players as columns in `games` (integrity: exactly one White
  and one Black) plus a view for per-player questions.
- **#14:** a shared `moves` table, putting the functional dependency
  (position, move) → next position in a table where it's a key (BCNF).
- **#15:** openings matched to positions by FEN text, so `positions` keeps
  meaning "positions from your games".

### Numbers at the end of the sprint

| | Sprint 0 | Sprint 1 |
|---|---|---|
| Tests | 5 | 69 |
| Migrations | 0 | 9 |
| Tables / views / domains | 0 | 6 / 1 / 1 |
| CI runs, all green | 6 | 12 more (18 in total) |

**Not finished:** #11, the lesson 1 exercise (Kalp's). Carried over to
Sprint 2 as its first item.

## Retro

**Went well**

- **Test-first, every time.** Each issue started with a `test:` commit
  that failed for the right reason, then went green a migration at a time
  (2 → 12 → 14 for #13; 3 → 29 → 34 for #14; 8 → 14 for #15). The
  Sprint 0 retro asked for this, and it happened.
- **Refactor first, then build.** #38 began by moving the test helpers into
  `TestData`; #40 began by moving the FEN rule into a domain. Both times the
  existing tests proved nothing broke before new work started.
- **Designs came from real data.** Looking at 587 real Chess.com games
  changed three decisions in #13 (permanent player ids, two unique game
  keys, aborted games). Checking every row of the Lichess list shaped #15
  (unique `fen`, non-unique `name`, apostrophes, accents).
- **The board looked after itself** once its automations were on.

**To improve**

- **The port clash cost time.** Port 8080 was taken twice by a passing
  Windows connection. The preview now uses 8090, and the one-line Windows
  fix is in the guide's troubleshooting table.
- **Docs can drift.** The guide was written mid-sprint and was already
  behind by the end (V7–V9, 69 tests). Fixed in this review; from now on the
  guide is updated in every sprint review.
- **#11 never started.** It's Kalp's, and it got crowded out by everything
  else. It needs a slot of its own, early.
- **Big pull requests.** #40 added 8,269 lines, almost all of them data
  (the list and its generated migration). Easy to review once you know, but
  intimidating at first sight. Sprint 2's import is big in *code*, so it
  should be split into several small PRs.

**Actions for Sprint 2**

- Kalp does #11 first, test-first, on their own branch with their own pull request.
- Split the import (#17) into small pull requests, each with its own tests.
- Update the guide in the sprint review, every sprint.
