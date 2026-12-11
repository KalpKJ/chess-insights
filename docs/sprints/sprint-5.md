# Sprint 5: Drills

**Dates:** 10 – 17 December 2026
**Goal:** turn my leaks into practice: a card for each leak, an engine's
better move to learn, cards that come back on a schedule, and a streak.

## Planning

### What's in, in order

| Order | Issue | What | Why here |
|---|---|---|---|
| 1 | #80 | Analyse every leak's position with Stockfish | New at planning: a card needs a better move, and my games give one for only 48 of 268 leaks |
| 2 | #29 | Drill cards from leaks: the position, a clickable board, the answer | Needs #80's analyses |
| 3 | #30 | Cards come back on a schedule; a "due today" page | Needs cards; saves every answer |
| 4 | #31 | A practice streak | Reads #30's answers: gaps and islands |

### Decisions made at planning

- **The better move comes from Stockfish, run locally** (Kalp's choice,
  #80). Each leak's position is analysed once, the top 3 moves and their
  evaluations saved, and new leaks analysed in the background after an
  import. Measured first: only 48 of the 268 leaks have another move of mine,
  played at least 3 times, that scored better than my overall score.
  Rejected: Lichess's online evaluations (needs the internet, rate limits,
  gaps in less common positions); my own games only (most cards would have
  no answer). Stockfish is GPL-3.0, run as a separate program; the Windows
  download gets Kalp's OK when #80 starts, and CI installs Ubuntu's package.
- **A right answer** is one of the engine's top 3 moves, within 0.3 pawns
  of the best, so an equally good move isn't marked wrong.
- **Leitner boxes** (Kalp's choice, #30): right moves a card up a box, wrong
  sends it to box 1; boxes come back in 1, 2, 4, 8, 16 and 32 days.
  Rejected: SM-2, Anki's rule (an "ease" per card and a 0 to 5 rating on
  every answer: more rules, more to explain, an extra choice each time).
- **Answers are clicked on the board** (Kalp's choice, #29): the piece, then
  its square. Each square is a button in a form, so it works with a
  keyboard, a screen reader and no JavaScript, like the replay. Rejected:
  typing the move.
- **At most 10 new cards a day**, most costly leak first, so 268 cards don't
  arrive on day one. (Claude's call; easy to change.)
- **Cards are kept by player, colour and position**, so a re-import or a
  leak that's been fixed never loses a card's history.

### Hidden scope, checked

Each story was read for pages, data or tools it assumes but that don't exist
yet:

- #29 assumed a "better move" the app couldn't produce: now #80.
- #29 needs a board you can click: the replay's `BoardView` grows buttons,
  in #29's criteria, with the replay unchanged.
- #30 needs every answer saved (also for #31) and a count on the dashboard:
  in its criteria.
- #80 needs Stockfish on CI: in its criteria (Ubuntu's package).

### Working agreements (from the Sprint 4 retro)

- Don't stack pull requests: merge one before building the next on it.
  Merged branches are now deleted automatically.
- Fix what gets in the way of checking work straight away, in its own small
  pull request.
- Judge speed by query medians; whole-page times only within one sitting.
- Merge `main` into a branch open for more than a day.
- A new or changed page fits 375 px and keeps Lighthouse accessibility at
  100 (Definition of Done).
- Still: one pull request per job, under about 1,000 lines (#29 is likely
  two: the cards and board, then answering); migrations end with
  `ANALYZE`; every query under 100 ms, recorded.

### Not in this sprint

- #11, Kalp's exercise: in the backlog until they want it.
- Hosting, the README and the portfolio (#32–#34): Sprint 6. Hosting will
  need Stockfish on the server too: noted for Sprint 6 planning.

## Review: what shipped

Finished on 10 December, a week before the due date.

| Issue | What | Pull request |
|---|---|---|
| #80 | Stockfish run locally over UCI (`UciEngine`); every leak's position analysed once, 18 half-moves deep, its top 3 moves saved (V17) | #82, #83 |
| #84 | Added mid-sprint: one look for the whole app, dark first; a header with tabs; buttons, fields and tables; a dashboard built around results, rating and leaks | #85, #86 |
| #29 | A card for each leak whose usual move loses more than 0.3 pawns (V18, V19): 79 of 268. A board to answer on, judged against Stockfish's top 3 | #87, #88 |
| #29, follow-up | Kalp's feedback on the board: gchessboard (MIT), draggable, with legal-move dots and no reloads; every move of a game judged by Stockfish (V20) in a scoresheet; each page says what it's for; actions look like buttons; more colour. Then gchessboard's own pieces and the move badges on the board | #89, #90 |
| #30 | Leitner boxes (`DrillScheduler`); every answer saved (V21); at most 10 new cards a day; a due-today page; the due count on the dashboard; answering as a POST | #91 |
| #31 | The practice streak, current and longest, by gaps and islands | #92 |

Also: the sprint 5 plan (#81) and lessons 29 to 35.

**The sprint goal was met.** Leaks are now practice:

- **Cards:** 79 cards, one for each leak where the usual move is a mistake.
  The leaks page says "your move is fine here" for the other 189.
- **Answering:** answered on a board you can drag or click, or play with the
  keyboard or without JavaScript.
- **The schedule:** cards come back on Leitner boxes, at most 10 new a day,
  with a streak to keep.
- **Accessibility:** Lighthouse 100 and axe clean on every page type, light
  and dark.
- **Phones:** every page fits 375 px with no sideways scroll.
- **Speed:** every new query is under the 100 ms budget on the real
  database:

| Query | Median |
|---|---|
| Every leak position, with the usual move's loss | 42 ms |
| Leaks page / leaks filtered | 31 ms / 35 ms |
| A player's cards, for the Drills page / one card | 18 ms / 1.3 ms |
| Replay a game, with its evaluations | 4.5 ms |
| A game's positions still to review | 5.7 ms |
| Cards due today | 0.26 ms |
| Practice streak, on a year of made-up answers (rolled back) | 3.0 ms |

Not a query, the engine's own time:

- **Leak analysis:** all 268 leak positions took 22 min 42 s once, at depth
  18. A new import analyses only new leaks.
- **Game review:** an 80-move game took 1.3 s at depth 12. Positions are
  shared, so the next game needed only 34 new ones.

The planning decisions held: Stockfish locally, a right answer in the top 3
and within 0.3 pawns, Leitner boxes, 10 new cards a day, and cards kept by
player, colour and position. One changed: answers are clicked on the board,
as planned, and then also dragged, once Kalp asked for a nicer board.

### Changed or added during the sprint

- **#29's scope narrowed** after #80's first run: in 189 of 268 leaks the
  usual move is already within 0.3 pawns of Stockfish's best, so only the
  79 mistakes became cards. The issue was rewritten to say so.
- **#84 was added** (the look), at Kalp's request, between #80 and #29.
- **The board changed four times:**
  - drawn SVG with Fantasy pieces (#85);
  - 64 buttons for answering (#88);
  - gchessboard (#89);
  - gchessboard's own Cburnett pieces (#90).

  Each change followed Kalp seeing the last one.
- **Game review** (judging every move) wasn't a story. It came from Kalp's
  feedback, and Kalp asked for it to be built at once, without a story.

### Found by looking, not in the plan

- **A slow view:** the first `move_losses` (V18) used a `WITH` twice, so
  PostgreSQL compared every leak with every analysed move: 64 ms. As a plain
  join it takes 42 ms.
- **The answered board showed the position before the move.** The tests
  checked the marked squares, not where the pieces stood.
- **Accessibility dropped twice:**
  - to 99, from coordinates inside each square's button, which didn't
    match the button's spoken name;
  - to 96, from gchessboard's own table of squares, where the board is
    only to look at.
- **The page test found the real Stockfish** through `local.properties`.
  It now sets `stockfish.path` to empty.
- **A stale preview.** I told Kalp the new pieces were in, but the preview
  was still running a branch from before they merged.

### Numbers at the end of the sprint

| | Sprint 0 | Sprint 1 | Sprint 2 | Sprint 3 | Sprint 4 | Sprint 5 |
|---|---|---|---|---|---|---|
| Tests | 5 | 69 | 146 | 295 | 399 | 569 |
| Migrations | 0 | 9 | 9 | 15 | 16 | 21 |
| Largest pull request (lines added) | | 8,269 (mostly data) | 838 | 1,872 | 1,087 | 3,891 (2,305 a vendored library) |
| CI runs, all green | 6 | 12 more (18) | 14 more (32) | 18 more (50) | 27 more (77) | 27 more (104) |
| Pages under `/players/{username}` | 0 | 0 | 0 | 7 | 8 | 11 |

**Not done:** nothing planned. #11 stays in the backlog.

## Retro

**Went well**

- **Measuring before deciding.** Counting at planning showed my own games
  answer only 48 of 268 leaks, which led to Stockfish. Measuring #80's first
  run showed 189 leaks had a fine usual move, which kept #29 to the 79
  worth drilling.
- **No stacked pull requests** (a Sprint 4 action). Every pull request was
  built on `main`. #90 and #91 were open together, a test merge showed they
  wouldn't conflict, and they merged in either order.
- **Looking at the pages, every time.** Three bugs the tests missed were
  found by looking: the board before the move, the 99 and the 96. Each got
  a test or a fix the same day.
- **Rules apart from storage.** `DrillScheduler` and `MoveQuality` are
  tested in milliseconds, with fakes and a fixed clock. The SQL is tested
  against the test database.
- **Saving work once.** Leak analyses and position evaluations are saved
  per position, so the engine never repeats itself.
- **Every query timed.** The one slow view was caught by its number (64 ms)
  before it merged.

**To improve**

- **Pull requests grew past the aim:**
  - #88: 1,445 lines;
  - #89: 3,891 lines, three asks in one, though 2,305 of those were a
    vendored library;
  - #83: 1,161 lines.
- **The look was built before it was agreed.** The board was rebuilt four
  times, each after Kalp saw the last version. A reference picked first
  would have saved three rounds.
- **"It's there" without checking.** I said the new pieces were in while the
  preview ran an old branch.
- **A check wrote to the real database.** Checking #30, I answered a card on
  the real data, then had to delete the answer. The streak timing did it
  properly: a transaction, then a rollback.
- **Mistakes in the red tests.** A wrong FEN, a draw without a draw ending,
  an expected position with the wrong piece moved. Four commits fixed tests,
  not code.

**Actions for Sprint 6**

- **Agree the look first.** For anything visual, show two or three options
  as screenshots or a quick mock-up, and get a pick before building.
- **Check what's running before saying it's there:** the branch, a fresh
  restart, then a look at the page.
- **Never check with real data.** Use the test database, or a transaction
  that's rolled back.
- **Keep the pull-request aim**, under about 1,000 lines, counting
  vendored files separately. Split a request with several parts into one
  pull request per part, unless asked otherwise.
- **Hosting needs Stockfish too** (carried from planning). It's in #32's
  criteria at Sprint 6 planning.
