# Lesson 31: from an engine's verdict to a card

#80 saved what Stockfish thinks of every leak. #29 turns that into practice:
a **card** for each leak where your usual move is a mistake. This lesson is
the first half, the cards' data. The second half draws a card as a board
you answer by clicking.

## The rule, and where it lives

At planning we settled on one number: a move more than **30 centipawns**
(0.3 pawns) below Stockfish's best is a mistake worth drilling. On your
games, 79 of 268 usual moves are mistakes; 189 are fine, and for those the
trouble comes later in the game.

The rule is written once, in Java:

```java
public record UsualMove(String san, String uci, int games, Integer loss) {
    public static final int MISTAKE_CENTIPAWNS = 30;
    public boolean fine()    { return loss != null && loss <= MISTAKE_CENTIPAWNS; }
    public boolean mistake() { return isMistake(loss); }
}
```

`loss` is an `Integer`, not an `int`, on purpose: `null` means "not analysed
yet", which is neither fine nor a mistake. With `int`, an unanalysed move
would read as 0, "perfect", and get no card for the wrong reason.

## The loss, worked out by the database

How much a move loses is arithmetic on rows the database already has: the
best move's score minus this move's. So it's a **view** (V18), a saved
query that reads like a table:

```sql
CREATE VIEW move_losses AS
SELECT m.position_id, m.uci,
       move_score(best.centipawns, best.mate) - move_score(m.centipawns, m.mate) AS loss
FROM analysed_moves m
JOIN analysed_moves best ON best.position_id = m.position_id AND best.rank = 1;
```

A table joined to itself is a **self-join**: `m` is the move you're asking
about and `best` is the engine's first choice in the same position.
`move_score` turns "mate in 3" into a number (100000 − 3), as
`Evaluation.asCentipawns` does in Java, so a mate always beats a score.

Both leak queries then add one line:

```sql
LEFT JOIN move_losses ml ON ml.position_id = l.position_id AND ml.uci = usual.uci
```

`LEFT`, so a leak that hasn't been analysed still shows, with a null loss.

### The version that was slower

The first `move_losses` scored the moves in a `WITH scored AS (...)` and
joined `scored` to itself. It gave the right answers, but the query that
lists every leak went from 40 ms to 64 ms. `EXPLAIN ANALYZE` showed why:
"Rows Removed by Join Filter: 237448". A `WITH` used twice is worked out in
full first, and PostgreSQL can't then look into it by key, so it compared
each of the 268 leaks with all 887 analysed moves. Written as a plain join,
with the scoring in a small `IMMUTABLE` SQL function that PostgreSQL copies
into the query, each leak reads a few rows by key: 42 ms. The numbers are in
[performance.md](../performance.md).

The lesson: a `WITH` is a fine way to name a step, but when you use it
twice, check the plan.

## Cards that outlive their leak

A leak isn't stored anywhere: it's worked out from your games every time
(lesson 23). A card has to last, though: #30 will remember how often you got
it right. So cards get their own table (V19):

```sql
CREATE TABLE drill_cards (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    player_id   bigint NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    color       text NOT NULL CHECK (color IN ('white', 'black')),
    position_id bigint NOT NULL REFERENCES positions (id) ON DELETE CASCADE,
    created_at  timestamptz NOT NULL,
    CONSTRAINT one_card_per_leak UNIQUE (player_id, color, position_id)
);
```

A card points at the player and the position, never at games. A re-import
deletes and re-adds games, but players and positions stay, so the card does
too (`DrillCardsSchemaTest.survivesTheGamesBeingImportedAgain`). And nothing
ever deletes a card when its leak goes away: you fixed the leak, but the
card's history is still yours.

Adding a card is safe to repeat:

```sql
INSERT INTO drill_cards (...) VALUES (...)
ON CONFLICT ON CONSTRAINT one_card_per_leak DO NOTHING
```

`jdbc.update` returns how many rows it added, 1 or 0, which is how
`CardMaker` counts only the new cards.

## Who makes the cards, and when

```
import → GamesImported → refresh leaks → PositionResultsRefreshed
       → LeakAnalyser (Stockfish) → LeaksAnalysed → CardMaker
```

Each arrow after the first is an **event**, as in lesson 29. The analyser
doesn't know cards exist; it just announces `LeaksAnalysed` when a run
ends. That keeps the packages pointing one way: `drills` uses `analysis`
and `insights`, and neither of them uses `drills`.

The analyser announces even when it had nothing to analyse, or no engine.
That mattered the first time this ran: all 268 leaks were already analysed
(by #80), so no analysis happened, but the announcement still came, and
`CardMaker` made all 79 cards as the app started.

## The leaks page

For a leak whose usual move is fine, the "Your move" cell now says *"Your
move is fine here: the trouble comes later."* There's no card to drill
there; the Replay link beside it is how to find where the game went wrong.

## Try it

```sql
-- In your cards' positions, the moves the engine judged that aren't its
-- first choice, the costliest first
SELECT p.fen, m.san, ml.loss
FROM drill_cards c
JOIN positions p ON p.id = c.position_id
JOIN analysed_moves m ON m.position_id = c.position_id
JOIN move_losses ml ON ml.position_id = m.position_id AND ml.uci = m.uci
WHERE m.rank IS NULL OR m.rank > 1
ORDER BY ml.loss DESC
LIMIT 5;
```

Then run `EXPLAIN ANALYZE` on [every-leak-position.sql](../../scripts/queries/every-leak-position.sql)
and find `Index Scan using analysed_moves_pkey` and `Index Scan using
one_move_per_rank`: that's the view being read by key, once per leak.
