# Lesson 34: cards that come back when you need them

#29 made 79 cards. Doing all 79 every day would be tiring, and doing them
at random would waste time on the ones you already know. #30 puts them on
a schedule.

## Leitner boxes

Sebastian Leitner's paper system, from the 1970s: flash cards sit in
numbered boxes, and the higher the box, the longer before you see the card
again.

| Box | Comes back after |
|---|---|
| 1 | 1 day |
| 2 | 2 days |
| 3 | 4 days |
| 4 | 8 days |
| 5 | 16 days |
| 6 | 32 days, and stays there |

- **Right:** up one box.
- **Wrong:** back to box 1, whatever box it was in.

A card you keep getting right fades into the background, and a card you
miss comes straight back. That's *spaced repetition*: each review comes
just before you'd forget.

The rule is one line of arithmetic:

```java
static int intervalDays(int box) {
    return 1 << (box - 1);   // 1, 2, 4, 8, 16, 32: a bit shift is ×2 each box
}
```

## Ten new cards a day

All 79 cards arriving on the first day would bury you. A new card has no
box until it's **introduced**: each day, up to 10 of the most costly new
cards go into box 1, due today. `DrillScheduler.dueToday` does this before
it lists the day's cards, so the dashboard's count and the due page always
agree:

```java
int room = NEW_PER_DAY - schedule.introducedOn(username, today);
if (room > 0) {
    schedule.introduce(username, today, room);
}
return schedule.due(username, today);
```

"Most costly" needs each card's cost, so V21 adds a `cost` column, and the
card maker keeps it current with `INSERT ... ON CONFLICT DO UPDATE`. To
tell whether the row was new or updated, the query uses
`RETURNING xmax = 0`. `xmax` is PostgreSQL's own record of which
transaction last changed a row, and it's 0 only on a row that was just
inserted.

## Rules apart from storage

`DrillScheduler` holds the rules and never touches SQL. `ScheduleRepository`
stores things and makes no decisions. So the rules are tested in
milliseconds, with a fake repository and a fixed clock:

```java
new DrillScheduler(cards, Clock.fixed(now, CHICAGO), CHICAGO)
```

`countsDaysInTheLocalTimeZone` checks a real trap: at 03:00 UTC on the
11th it's still the 10th in Chicago, so a card due on the 11th isn't due
yet. Days are local days, as on the rating chart.

## Answering changes something, so it's a POST

Until now, answering was a GET (`?move=g1f3`), which only reads. Now an
answer is saved, so it's a **POST**, and the server answers with a
**303 See Other** redirect to the verdict:

```
POST /players/x/drills/7   move=g1f3   →  303, Location: /drills/7?move=g1f3
GET  /players/x/drills/7?move=g1f3     →  the verdict
```

This is the *Post/Redirect/Get* pattern. Reloading the verdict page
repeats the GET, never the POST, so an answer can't be saved twice by
accident.

On the button board, only the final click posts. HTML lets one button
override its form's method:

```html
<button name="move" value="g1f3" formmethod="post">
```

`drill.js` does the same with `fetch(..., { method: 'POST' })`. fetch
follows the redirect itself, and `response.url` is the verdict's address,
which goes into the address bar.

## Leading through the day's cards

The due page lists today's cards and starts with the first. Each verdict
offers **Next card** (the next one due, not this one) and says how many
are left. A card you've just answered is no longer due: it's moved to its
next day.

## Every answer is kept

`drill_answers` holds one row per answer: the card, the move, right or
wrong, and when. Nothing reads it yet. #31's streak will.

## Try it

- Answer a card, then in `psql`:
  `SELECT box, due_on FROM drill_cards WHERE id = 1;`
- Answer it wrong and watch `box` go back to 1.
- Run [cards-due-today.sql](../../scripts/queries/cards-due-today.sql)
  with `EXPLAIN ANALYZE` and find the `drill_cards_due` index.
