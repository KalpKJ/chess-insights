# Lesson 27: replaying a game on a board

#26 lets you open any game and step through it on a board. At planning you
chose to have the server draw the board, the way it draws the rating chart,
instead of using a JavaScript board library. This lesson shows what that
looks like, and how little JavaScript a page needs when every state has an
address.

## Every position has an address

```
/players/Kalp1610/games/6377?ply=12
```

`ply` is the half-move: 0 is the start, 1 after White's first move, and so
on. So "next" is just a link to `ply=13`, "previous" to `ply=11`. With no
JavaScript at all, you can step through a game, bookmark a position, send it
to someone, or press Back. The controller only has to turn a ply into a
board:

```java
int at = game.clamp(ply);                       // 0 to the last move, whatever was asked
boolean whiteAtBottom = game.color().equals("white") != flip;
… BoardView.of(game.fenAt(at), whiteAtBottom, lastMove) …
```

`clamp` means a made-up `?ply=999` shows the final position instead of an
error. `!=` between two booleans is "exclusive or": the board opens from
**your** side, and `flip=true` turns it round.

## The data was already there

Lesson 5's design pays off again. A game is a numbered list of moves
(`game_moves`), and each move points to the position it leads to, stored as
FEN. So the replay is one short query:

```sql
SELECT gm.ply, m.san, m.uci, p.fen
FROM game_moves gm
JOIN moves m     ON m.id = gm.move_id
JOIN positions p ON p.id = m.to_position_id
WHERE gm.game_id = ?
ORDER BY gm.ply
```

There's no chess engine on the page and no move generation: every position
was worked out once, at import, by chesslib (lesson 8). Each step through the
game just reads the next stored FEN. 3.6 ms on your latest game.

The other query reads the game only **if you played it**: it joins through
`player_games` on your name, so someone else's game number answers 404, the
same "it isn't yours, so it doesn't exist here" rule as every player page.

## Drawing a board from a FEN

`BoardView` turns a FEN into 64 squares with positions, like `RatingChart`
turns ratings into points. The first field of a FEN lists the ranks from 8
down to 1, letters for pieces (uppercase White, lowercase Black) and digits
for runs of empty squares:

```
rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR
```

`4p3` is the 5th rank: four empty squares, a black pawn on e5, three empty.
The loop reads each character, skipping ahead on a digit.

Then for each of the 64 places on screen, which square is it? From White's
side, the top-left is a8; from Black's, h1. Two lines decide it:

```java
int rank = whiteAtBottom ? 7 - row : row;
int file = whiteAtBottom ? column : 7 - column;
```

and a square is light when `(file + rank)` is odd (a1 is dark, a8 is light).
The unit tests pin all of this, including a flipped board, and the mutation
check (ranks the wrong way round) failed exactly the three orientation tests.

### Pieces are text

The pieces are Unicode characters: ♚ ♛ ♜ ♝ ♞ ♟. Both sides use the solid
set, filled white (with a dark outline) or black by CSS, which reads better
than the outline symbols. No images, no licence, and they scale with the
board.

**Update (#84): pieces are now pictures.** Unicode pieces look different on
every computer, because each font draws its own. For #84 you chose the
Fantasy set (MIT licence, by Maurizio Monge). Its 12 SVG files live in
`static/pieces/fantasy/`, named by colour and piece: `wK` is the White king,
`bN` a Black knight. `BoardView` now hands the template that name instead of
a symbol. The board draws each piece with SVG's `<image>`:

```html
<image th:href="@{/pieces/fantasy/{piece}.svg(piece=${s.piece()})}"
       th:x="${s.x()}" th:y="${s.y()}" width="45" height="45" aria-hidden="true"/>
```

`@{…}` gives each file a versioned address, `wK-<hash>.svg` (lesson 28), so
browsers keep the pieces for a year. The coordinates moved inside the edge
squares, as on a printed board. Each is drawn right after its square, and
CSS colours it in the other square's wood: `.square.light + .coord` means
"a coordinate straight after a light square".

## A board a screen reader can follow

To a screen reader, 32 chess symbols in a grid are noise. So the pieces are
`aria-hidden="true"`, and the board is one image with a sentence:

```html
<svg role="img" aria-label="After 5... O-O. White to move.">
<figcaption role="status">After 5... O-O. White to move.</figcaption>
```

`describe(ply)` writes it: whose move it is (from the FEN's second field)
and the move just played, numbered the way people write moves on their own
(`5... O-O` for Black's). The move list beside the board marks the current
move with `aria-current="step"`.

## The only JavaScript: arrow keys

```js
document.addEventListener('keydown', function (event) {
  if (event.target.closest('input, select, textarea') || event.ctrlKey || event.altKey || event.metaKey) {
    return;
  }
  var key = { ArrowLeft: 'prev', ArrowRight: 'next', Home: 'first', End: 'last' }[event.key];
  var link = key && document.querySelector('a[data-key="' + key + '"]');
  if (link) {
    event.preventDefault();
    window.location.href = link.href;
  }
});
```

It doesn't know anything about chess or plies: it finds the link marked for
that key and follows it. The links already do the work; the script is only a
shortcut to them. That's **progressive enhancement**: the page works without
it, and is nicer with it. It leaves keys alone in form fields and with Ctrl,
Alt or Cmd, so browser shortcuts still work.

## Opening a game where it reached a position

The games page lists the games that reached a position. Each now opens its
replay at that position. But a game can reach a position by a different move
order, at a different move. So the games query now groups by game and keeps
`min(gm.ply)`: the first time that game got there. The test plays the knights
out and back first, so 1.e4 e5 arrives at ply 6, and the link says `ply=6`.

## Checked on a real game

You against SOUMYAmate, 2 December, blitz, a win as Black. It opened from
Black's side (h1 top-left). After 1...d6 it showed d7 and d6 highlighted and
"After 1... d6. White to move". → went to 2.c4, End to 27...Rxa8 (with no Next
link there), Home back to the start, and the flip kept itself on Next. At 375
px the board filled the width with the moves below it, nothing scrolling
sideways.

## How it was built

| Commit | Step |
|---|---|
| `test: expect to replay a game on a board, a position per address` | Red: 24 new test cases |
| `feat: read one of the player's games with every move and position` | `Replay`, the queries |
| `feat: work out where a position's squares and pieces go on an SVG board` | `BoardView` |
| `feat: replay a game on the board, a position per address, with arrow keys` | The page, `replay.js` |
| `feat: open each listed game's replay where it reached the position` | Green: 374 tests |
| `docs: add the replay page to the diagram, and time its query` | 3.6 ms |

## Part 2: from a leak to a game

A leak is a position, not a game, but it's more useful to see a real game
that reached it. The leaks query already had one: the `reach` subquery
(lesson 19) picks the newest game that reached the position, and the leak's
line is that game's moves up to there. So a `Leak` only needed that game's id:

```java
public record Leak(…, UsualMove usualMove, long gameId) {

    /** Where in that game it reached the position, so its replay opens there. */
    public int ply() {
        return line.steps().size();
    }
}
```

The ply needs no new column: a line of 4 moves ends at ply 4. Both the leaks
page ("Replay") and the dashboard's top leaks ("replay a game") link to
`/players/{username}/games/{gameId}?ply={ply}`.

On your data, with blitz chosen, the Philidor leak opened a game "After 2...
d6. White to move." and 1.e4 d6 2.Bc4 Nf6 3.d3 opened one "After 3. d3. Black
to move.": each the leak's own position, with you to move, as a leak always
is.

| Commit | Step |
|---|---|
| `test: expect each leak to open a game at its position` | Red: 3 new test cases |
| `feat: name the game each leak's line comes from` | `Leak.gameId`, `ply()` |
| `feat: open a game at each leak's position, from the leaks page and the dashboard` | Green: 391 tests |

## Your turn

Open one of your losses from the games page and step through it with the
arrow keys. At which move did it turn? Then follow the same moves in the
opening tree, one click at a time: did you play the same move there in your
other games?
