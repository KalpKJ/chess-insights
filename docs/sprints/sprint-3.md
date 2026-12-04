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

## Review: what shipped

Finished on 3 December, six days before the due date.

| Issue | What | Pull request |
|---|---|---|
| #24 | Measuring set up (`scripts/measure.py`, `docs/performance.md`); indexes on `moves.to_position_id` (V10) and `game_moves.move_id` (V11) | #56 |
| #54 | Whose games were imported (`imported_players`, V12), a page per player, a list on the home page | #57 |
| #19 | Results by colour and time control, with percentages that add up to 100 | #58 |
| #21 | Rating over time: a chart per time control, drawn as SVG with no JavaScript | #59 |
| #20 | Results by opening, each game named after its deepest named position; V13 and V14 | #60 |
| #22 | The opening tree, move by move, with the position in the address | #61 |
| #23 | Leaks, most costly first; the games behind a position; V15 | #62 |

Also: the sprint 3 plan (#55) and lessons 13 to 19.

**The sprint goal was met on real data.** Every insight runs over Kalp's
3,130 games, and every query is under the 100 ms budget, measured and
recorded in `docs/performance.md`:

| Query | Median |
|---|---|
| Results by colour and time control | 15.3 ms |
| Daily closing ratings / best ratings | 15.2 ms / 14.5 ms |
| Results by opening | 33 ms (was 281 ms) |
| Opening tree: walk a line / moves from a position | 0.3 ms / 19 ms |
| Leaks | 35 ms (was 450 ms to 1 s) |
| Games behind a position | 18 ms |

Three of those needed more than an index. Results by opening stored which
opening names each position (V13, kept in step by triggers) and refreshed
the planner's statistics (V14). Leaks saved each player's results per
position in a materialized view (V15), refreshed after each import through
an event.

### Found on real data, not in the plan

- A game's stored rating is the rating **after** the game, not before; #21
  was corrected before it was built.
- Bullet's "best" rating sat above its own chart: reached mid-day, while the
  chart shows each day's close. The wording changed, test first.
- The results-by-opening timings swung from 65 to 490 ms: parallel workers
  starting slowly on Windows. The fix removed the full read that needed them.
- A new column has no statistics until `ANALYZE`: the planner guessed
  159,001 named positions instead of 372 and read whole tables.

### Numbers at the end of the sprint

| | Sprint 0 | Sprint 1 | Sprint 2 | Sprint 3 |
|---|---|---|---|---|
| Tests | 5 | 69 | 146 | 295 |
| Migrations | 0 | 9 | 9 | 15 |
| Largest pull request (lines added) | | 8,269 (mostly data) | 838 | 1,872 |
| CI runs, all green | 6 | 12 more (18) | 14 more (32) | 18 more (50) |
| Pages under `/players/{username}` | 0 | 0 | 0 | 7 |

**Not done:** nothing planned. #11 stays in the backlog; #52 is in Sprint 4
as agreed.

## Retro

**Went well**

- **Measuring first** (the Sprint 2 action). Because #24 came first, every
  query was timed before it merged, and the three that were too slow were
  caught with numbers, not guesses: 281 ms, 450 ms, and a run that swung
  from 65 to 490 ms.
- **Changing the data, not just the query.** Where tuning couldn't help,
  the fix was to store an answer once (V13, V15) and keep it right in one
  place: triggers in the database, an event after an import.
- **Test first, every story, and a mutation check every story.** Each
  deliberate break (the first named position instead of the deepest,
  counting a game twice, `>` instead of `>=`, a missing `@EventListener`)
  failed exactly the test meant to catch it.
- **Looking at the real pages** caught what the tests passed: the bullet
  chart's "best", "906 of 1143" without a comma, the stored rating's meaning.
- **Done early.** Seven stories in two days of work, against a week.

**To improve**

- **Pull requests grew again.** The import's were 539 to 838 lines; these
  were 676 to 1,872. #62 did three jobs: the saved view and its event, the
  leaks, and a games page that hadn't been planned.
- **Hidden scope.** "Links to the games it comes from" (#23) needed a page
  nobody had planned. It surfaced while building, not at planning.
- **Repetition.** Seven controllers repeat "find the imported player, or
  answer 404", and three pages repeat the same results cells. Now #63.
- **Planner surprises.** A new column or view has no statistics until
  `ANALYZE`, and nothing reminded anyone. It cost a slow query and an extra
  migration (V14).
- **Small samples look like answers.** Sorted by score, the openings page
  puts 5-game openings at 80–100% first. The numbers are right; what they
  mean isn't clear on the page.

**Actions for Sprint 4**

- **#63 first:** one place to find the imported player, before Sprint 4
  adds more pages.
- **Split by job:** one pull request per job, aiming under about 1,000
  lines; a page the story needs but doesn't name becomes its own issue.
- **At planning, read each story's criteria for pages or data it assumes**
  but that don't exist yet.
- **Migrations checklist:** a migration that adds a column or view queries
  will filter on ends with `ANALYZE` (added to `CONTRIBUTING.md`).
- **Decide at Sprint 4 planning how pages show how sure a number is**
  (games behind it, or a range), as part of the dashboard (#25) and design
  pass (#28).
