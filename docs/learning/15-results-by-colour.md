# Lesson 15: your first insight, results by colour and time control

The first page that tells you something about your chess (#19): for each
time control and colour, how many games, how often you won, drew and lost,
and your score.

## The query

```sql
SELECT pg.color,
       pg.time_class,
       count(*)                                    AS games,
       count(*) FILTER (WHERE pg.outcome = 'win')  AS wins,
       count(*) FILTER (WHERE pg.outcome = 'draw') AS draws,
       count(*) FILTER (WHERE pg.outcome = 'loss') AS losses
FROM player_games pg
JOIN imported_players ip ON ip.player_id = pg.player_id
JOIN players p           ON p.id = ip.player_id
WHERE lower(p.username) = lower(?)
GROUP BY pg.color, pg.time_class
ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], pg.time_class),
         pg.color DESC
```

Read it in the order PostgreSQL works, not top to bottom:

1. **`FROM ... JOIN ... WHERE`**: your rows in `player_games`, the view from
   lesson 4 that shows every game once from each player's side. Joining
   `imported_players` keeps this to imported players: an opponent's name
   finds nothing.
2. **`GROUP BY pg.color, pg.time_class`**: one group per combination,
   e.g. (white, blitz). A group only exists if some row falls in it, which
   is how "groups with no games don't appear" comes for free.
3. **The `SELECT` list**, once per group.
4. **`ORDER BY`**: the rows' order.

### Conditional counts with FILTER

`count(*)` counts the rows in a group. `count(*) FILTER (WHERE pg.outcome =
'win')` counts only those that pass the condition. Three filtered counts
read the rows **once**, instead of three separate queries. The same thing in
older SQL:

```sql
sum(CASE WHEN pg.outcome = 'win' THEN 1 ELSE 0 END) AS wins
```

### Sorting by a list, not the alphabet

Alphabetically, the time controls come out blitz, bullet, daily, rapid.
`array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], pg.time_class)`
gives each one its place in that list (1 to 4), and the rows sort by that
number. `pg.color DESC` puts white before black, since "w" comes after "b".

It took 15 ms on your 3,130 games (now in `docs/performance.md`).

## Percentages that add up to 100

The acceptance criteria say each row's won, drawn and lost add up to 100.
Rounding each one on its own breaks that: 1 win, 1 draw, 1 loss is 33.33%
each, which rounds to 33 + 33 + 33 = 99.

The fix is the **largest remainder method** (also used to share out seats in
some parliaments):

1. Round every share **down**: 33, 33, 33. That's 99, so 1 point is missing.
2. Give the missing points, one each, to the shares that lost the most by
   rounding down. On a tie, the earlier share gets it: 34, 33, 33.

```java
percentages[i] = counts[i] * 100 / total;     // rounded down
remainders[i] = counts[i] * 100L % total;     // what rounding down threw away
```

Both lines use **whole-number arithmetic**: `/` between `int`s rounds down,
and `%` is the remainder. No `double`, so no tiny floating-point errors
deciding which share gets the point.

### Testing every case

Five examples check the method on chosen inputs. One more test checks the
**property** on every combination of up to 30 wins, draws and losses: 29,790
cases, all adding up to 100, in a fraction of a second. When the spare-point
step was removed on purpose (the mutation check), it failed at once, on the
first counterexample: 0 wins, 1 draw, 2 losses, which rounds down to
0 + 33 + 66 = 99.

## Score

```java
public double score() {
    return (wins + draws / 2.0) * 100 / games;
}
```

`draws / 2.0`, not `draws / 2`: with two `int`s Java would round down, and
one draw would count as nothing. The `2.0` makes it a `double` division.
The page shows it with one decimal place:
`#numbers.formatDecimal(row.score(), 1, 1)`.

## The page

- **`/players/{username}/results`**, linked from your player page. Someone
  never imported gets the same 404 page as lesson 14.
- **A real HTML table**: `<thead>`, `<th scope="col">` (so screen readers
  can say which column a number is in), and numbers right-aligned.
- **`font-variant-numeric: tabular-nums`** gives every digit the same
  width, so the numbers line up down each column.
- **`th:with="shares=${row.percentages()}"`** works the percentages out once
  per row and names them `shares` for the three cells that use them.

## Your results

| | White | Black |
|---|---|---|
| Bullet | 4 games, 50.0% | 7 games, 0.0% |
| Blitz | 1,024 games, 50.0% | 1,022 games, 50.0% |
| Rapid | 513 games, 54.3% | 499 games, 50.4% |
| Daily | 28 games, 55.4% | 33 games, 60.6% |

The games add up to 3,130, the total on your home page, which is a quick
check the grouping lost nothing. Blitz is dead even; rapid with White is
your best regular combination.

## How it was built

| Commit | Step |
|---|---|
| `test: expect results by colour and time control, with percentages that add up to 100` | Red: 17 new test cases |
| `feat: split counts into whole percentages that add up to 100` | The method |
| `feat: count a player's results by colour and time control` | The query |
| `feat: show a player's results by colour and time control` | The page |
| `feat: link the results from the player page` | Green: 183 tests |
| `docs: time the results query` | 15 ms |

## Your turn

Rapid with White scores 54.3%, but with Black only 50.4%. Write a query in
`psql` that splits your **rapid games as Black** by `ended_by` (how they
ended). Do you lose more on time, or by resigning?
