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

## Review

(At the end of the sprint.)

## Retro

(At the end of the sprint.)
