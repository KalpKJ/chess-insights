# Lesson 32: a board you can click, with no JavaScript

Lesson 31 made the cards. This lesson draws one: the position from your
side, and you answer by clicking a piece and then its square. Then the app
says whether your move is one of Stockfish's best.

## Why not the replay's board?

The replay draws its board as one SVG picture (lesson 26). A picture is
fine to look at, but you can't put form buttons inside an SVG: a `<button>`
is HTML. So a card's board is HTML, 64 `<button>`s in a CSS grid:

```css
.drill-board {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  aspect-ratio: 1;
}
```

`aspect-ratio: 1` keeps it square at any width, and `minmax(0, 1fr)` lets
the columns shrink below the pieces' natural size on a phone. Both boards
take their squares from the same `BoardView`, so they face the same way and
use the same wood colours.

## Two clicks, one parameter

Without JavaScript, every click is a whole page request. The trick is
that every button sends one value, `move`, and the page reads how far the
answer has got from it:

| `move` | Means | The page shows |
|---|---|---|
| (none) | nothing chosen | your pieces as buttons |
| `g8` | the knight on g8 is chosen | every square as a destination |
| `g8f6` | the move g8–f6 is played | the verdict |

`DrillBoard` works out each button's value, and it's unit tested without a
web page:

```java
} else if (square == from) {
    action = "";                      // the chosen piece: put it back
} else if (mine) {
    action = square.name();           // another of your pieces: choose it instead
} else {
    action = from.name() + square.name() + promotion(from, square, white);
}
```

A square that does nothing yet (an empty square before you choose a
piece) is a `disabled` button. Tab skips it, but a screen reader still
reads it, so you can explore the whole board.

Because every step is a plain GET with its own address, the back button
undoes a click, and a half-finished answer can be bookmarked. #30 will
switch the last step to a POST, because then answering will change
something: it'll be recorded.

Try it: open a card, choose a piece, and look at the address bar.

## An illegal move

`g8g5` is a knight going nowhere a knight can. `Moves.isLegal` asks
chesslib for the position's legal moves and looks for it. If it isn't
there, the page says so and shows the board again, with nothing chosen:

```java
if (!Moves.isLegal(fen, move)) {
    return page.addObject("board", DrillBoard.choosing(fen, drill.color(), null))
               .addObject("illegal", true);
}
```

The message has `role="alert"`, so a screen reader says it as soon as the
page loads.

## Right or wrong

The rule we agreed at planning: right if it's one of Stockfish's top 3
**and** no more than 30 centipawns below its best. That's the same 30 as
the line that made the card (`UsualMove.MISTAKE_CENTIPAWNS`), so the two
can't drift apart.

```java
boolean right = yours != null && yours.rank() != null
        && best.evaluation().asCentipawns() - yours.evaluation().asCentipawns() <= MISTAKE_CENTIPAWNS;
```

Why both? Stockfish's third choice can be much worse than its first: say
its three were worth +0.45, +0.15 and −0.60. "In the top 3" alone would
accept a real mistake.

A move Stockfish never looked at has no evaluation. The page says it's
"not among Stockfish's top 3" rather than inventing a number: asking the
engine while you wait would take a second or more.

## Two things the checks caught

1. **The answered board showed the position before the move.** The tests
   checked the marked squares but not where the pieces were; one look at
   the page showed the knight still on g8. `Moves.after` now plays the
   move with chesslib, and a test checks that f6 has the knight.
2. **Lighthouse scored 99.** Two reasons:
   - A `<form>` can't take `role="group"`, so the role moved to a `<div>`
     inside it.
   - Each button's spoken name is "a1, white rook", but its visible text
     included the coordinate "1". WCAG asks that a control's visible text
     be part of its name, so speech-recognition users can say what they
     see. The coordinates now sit in a separate layer over the board,
     `aria-hidden` and with `pointer-events: none`, so clicks pass through
     to the buttons.

## Try it

- Open Drills and answer a card with the keyboard only: Tab to a piece,
  Enter, Tab to a square, Enter.
- Answer one with a screen reader (Narrator: Ctrl + Win + Enter) and
  listen to the squares.
- In [a-drill.sql](../../scripts/queries/a-drill.sql), change `min(id)`
  to a card of yours and compare the usual move's score with the leaks
  page.
