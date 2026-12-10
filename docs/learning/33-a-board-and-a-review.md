# Lesson 33: a real board, and every move judged

After #29 you said the board didn't feel good: click, click, reload. You
also said a game's move list told you nothing about which moves were good.
This lesson covers four changes:

- the drill and replay boards become **gchessboard**;
- Stockfish **reviews each game** you open;
- every move gets a **label**;
- each page **explains itself**.

## gchessboard: a library as an extra, not a requirement

[gchessboard](https://github.com/mganjoo/gchessboard) (MIT) is a *web
component*: a custom HTML element, `<g-chess-board>`, that brings its own
drawing, dragging and keyboard handling. Chessground (Lichess's board) does
more, but it's GPL-3.0: shipping it would have made this whole app GPL.

The pages still work without JavaScript. The server draws a board as
before, and the script swaps the library's board in:

```js
const board = document.createElement('g-chess-board');
board.setAttribute('fen', frame.dataset.fen.split(' ')[0]);
...
frame.classList.add('enhanced');   // CSS hides the server's board
frame.appendChild(board);
```

This is **progressive enhancement**: the plain page is the foundation, and
the script improves it where it can. If the library fails to load, nothing
breaks.

### Legal-move dots

gchessboard knows nothing about chess rules. The server does (chesslib),
so it sends every legal move with the page, as JSON in an attribute:

```html
<div class="drill-frame" data-legal='{"g8":["f6","h6"], ...}'>
```

When you pick a piece up, the board asks where it may go:

```js
board.addEventListener('movestart', event =>
  event.detail.setTargets(legal[event.detail.from] || []));
```

The library draws a dot on each target, and refuses every other square.

### No reload

When the move lands, `drill.js` fetches the answer page, takes its
`<main>`, and puts it in place of the current one. `history.pushState`
changes the address, so the back button still returns to the question.
Focus moves to the verdict, so a screen reader reads it out.

The replay goes further. Every position comes with the page, in a
`<script type="application/json">` (JSON, so the browser never runs it),
so stepping through a game makes no requests at all.

## Reviewing a game

To label a move you need two numbers: how good the position was **before**
it, and how good it is **after** it. Asking Stockfish about each position
once covers both: position *n* is "after" for move *n* and "before" for
move *n + 1*.

- **Saved per position, not per game** (`position_evaluations`, V20). Your
  3,133 games share their openings, so the second game reviewed needed only
  34 new positions, not 81.
- **Depth 12, not 18.** A game took 1.3 s at that depth. The leaks used 18
  because each one is studied closely; a review only needs to tell good
  moves from bad.
- **Started by opening the game.** `GameController` announces
  `GameOpened`, and `GameReviewer` (analysis package) does the work on the
  analysis thread. Insights never calls analysis directly, so the
  packages still depend one way only.
- **The page waits with htmx.** It asks `/games/{id}/review` every 3
  seconds. When the review is done, the answer carries an `HX-Refresh`
  header and htmx reloads the page.

## Labels: winning chances, not pawns

Losing 2 pawns at +8 doesn't matter: you're still winning. Losing 2 pawns
at 0 decides the game. So the label measures **winning chances**, with
Lichess's formula:

```java
static double winningChance(int centipawns) {
    return 50 + 50 * (2 / (1 + Math.exp(-0.00368208 * centipawns)) - 1);
}
```

| Winning chance given away | Label | Sign |
|---|---|---|
| Stockfish's own move, or mate | best | ✓ |
| under 5 points | good | (none) |
| 5 to 10 | inaccuracy | ?! |
| 10 to 15 | mistake | ? |
| 15 or more | blunder | ?? |

`MoveQualityTest` pins each case, including "+8 to +6 is still good".

## A scoresheet instead of a long list

The moves sit in a numbered table, White and Black side by side, inside a
box that scrolls on its own beside the board. The current move is
highlighted and kept in view. Each label is a coloured pill with its sign,
and a visually hidden word ("blunder") for screen readers, so colour is
never the only signal.

## Pages that explain themselves

Each tab now opens with one plain sentence on what it shows and how to use
it ("A leak is a position you reach often and score badly from..."). The
actions that were bare links (Tree, Games, Replay, Practise) are buttons.
Scores well above or below 50%, and each game's win or loss, are green or
red; the number says it too.

## Two things the checks caught

1. **Lighthouse dropped to 96 on the replay.** gchessboard draws its board
   as a table and labels its cells, which rules forbid on plain cells.
   Where the board is only to look at, the caption already says the
   position, so the board gets `aria-hidden="true"`. While you're
   answering a drill it stays visible to screen readers: that's how you
   play with a keyboard.
2. **The page test found your Stockfish.** `local.properties` set
   `stockfish.path`, so the "Stockfish isn't set up" test failed on your
   machine. `@TestPropertySource(properties = "stockfish.path=")` pins it.

## Try it

- Open any game and watch the review finish, then step through with ←
  and →.
- Drag a piece on a drill card, then try one where it can't go.
- In `psql`, run [positions-to-review.sql](../../scripts/queries/positions-to-review.sql)
  before and after opening a new game.
