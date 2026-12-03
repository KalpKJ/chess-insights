# Sprint 3: Insights

**Dates:** 2 – 9 December 2026
**Goal:** answer my first questions with SQL, over my own 3,130 games.

## Planning

### What's in, in order

| Order | Issue | What | Why here |
|---|---|---|---|
| 1 | #24 | Set up measuring; index foreign keys where timings justify it | Sprint 2 retro action: measure first, so every query is timed from the start |
| 2 | #54 | Remember whose games were imported (`imported_players`) | Every insight needs to know who "me" is |
| 3 | #19 | Results by colour and time control | Simplest query: `GROUP BY` and `FILTER` |
| 4 | #21 | Rating over time | Window functions |
| 5 | #20 | Results by opening | Joins to the opening names, "deepest named position" |
| 6 | #22 | Opening tree | Walking the position graph |
| 7 | #23 | Leaks | Builds on #22: CTEs over the same graph |

### Decisions made at planning

- **Who "me" is** (Kalp chose design A): a small `imported_players` table
  remembers each imported username and when. Insight pages live under the
  player (`/players/{username}/...`). Rejected: one username in the settings
  (single-user, can drift from the data) and any username in the address
  (the 2,782 opponents with a game or two would look like users).
- **#52, import progress, goes to Sprint 4** (Kalp's choice), where HTMX
  arrives for the filters (#27): progress polling uses the same tool.
- **#24 re-planned.** Its old rule, "every insight query under 100 ms",
  can't be checked before the queries exist. It moved into each insight
  story's acceptance criteria. #24 itself now sets up the measuring
  (`docs/performance.md`) and handles the foreign-key indexes measured in
  Sprint 2.
- **Definitions written into the issues**, so "done" can be tested:
  - *Score* = (wins + ½ × draws) / games.
  - A game's *opening* = the deepest named position it reached.
  - A *leak* = a position, with me to move, reached in at least 5 games,
    where my score is below my overall score with that colour, costed as
    games × the score drop. The old wording compared my move with "the
    average from that position", which would need other players' games.
- **Each insight gets a plain page now.** Making them look good is Sprint 4
  (#25 dashboard, #28 design pass).

### Not in this sprint

- #11, Kalp's exercise: in the backlog until they want it.
- #52: Sprint 4.

## Review

(At the end of the sprint.)

## Retro

(At the end of the sprint.)
