# Lesson 21: saying how sure a number is

#65 came from the Sprint 3 retro: sorted by score, the openings page put
5-game openings at 80–100% at the top. The numbers were right; what they
meant wasn't clear. At planning you chose to **mark** small samples, not hide
them or add a range: every score keeps its number of games beside it, and a
score from fewer than 20 games is faded with "few games" in words.

## Why 20, and why it matters

Flip a fair coin 5 times and getting 4 or more heads (80% or better) happens
about one time in five. Over 20 flips, 16 or more heads happens about once in
170. A score works the
same way: with few games, a "great" opening may just be a lucky week.

20 isn't a law of nature; it's a sensible line for a page you read at a
glance. What matters is that it's **written once**, so changing it is one
edit.

On your data: **62 of the 99** rows on the openings page come from fewer than
20 games. Sorted by score, the whole first screen is marked.

## The threshold, once

```java
public interface Tally {

    int FEW_GAMES = 20;

    default boolean fewGames() {
        return games() < FEW_GAMES;
    }
    ...
}
```

A field in an interface is automatically `public static final`: a constant.
`ResultRow`, `OpeningRow` and `TreeMove` get `fewGames()` for free, because
they're all a `Tally` (lesson 20). `Leak` isn't a `Tally` (it counts points,
not wins, draws and losses), so it has its own `fewGames()`, using the same
constant.

### Getting the number into the page

The page says "fewer than 20 games", and that 20 mustn't be typed into the
template: it would be a second copy. Thymeleaf can't read a static constant
(lesson 16). So a `@ControllerAdvice`, like lesson 20's, adds it to every
insight page's model:

```java
@ControllerAdvice(basePackageClasses = FewGamesModel.class)
class FewGamesModel {

    @ModelAttribute("fewGames")
    int fewGames() {
        return Tally.FEW_GAMES;
    }
}
```

`@ModelAttribute` on a method in an advice runs before every controller it
applies to and puts its result in the model. `basePackageClasses` limits it
to the `insights` package.

## The mark, once

Lesson 20's fragment made this a change in one place:

```html
<th:block th:fragment="score(value, few)">
  <td class="num" th:unless="${few}" th:text="...">40.0%</td>
  <td class="num few" th:if="${few}">
    <th:block th:text="...">40.0%</th:block> <span class="few-label">few games</span>
  </td>
</th:block>
```

The results, openings and tree pages get it through `cells(tally)`; the leaks
page calls `score(...)` directly with `leak.fewGames()`.

### Not colour alone

The fading is grey text (`--muted`), but the warning is the **words** "few
games". Colour alone fails for anyone who can't tell the shades apart, for a
screen reader, and on a printout. The grey was checked too: `#6b665d` on the
page's `#f6f3ec` is a contrast of **5.1 : 1**, above the 4.5 : 1 that WCAG AA
asks of normal text, so the faded number is still readable.

## Found by looking

The first screenshot showed "80.0% few" on one line and "games" on the next:
the label broke inside a narrow cell. It now sits on its own line under the
score (`display: block`).

On the way, a second surprise: after the CSS changed, the browser kept its
**cached** copy of `app.css`, and the page looked unchanged until the file was
fetched again. Every visitor would see that after each CSS update. That's
noted on #28, the design pass, where static files will get a version in their
address.

## How it was built

| Commit | Step |
|---|---|
| `test: expect scores from fewer than 20 games to be marked on every page` | Red: 7 new test cases |
| `feat: say when a score comes from fewer than 20 games, with the threshold written once` | `Tally.FEW_GAMES`, `fewGames()`, `FewGamesModel` |
| `feat: fade and label scores from few games on every results table` | The fragment, the note, the CSS: green, 302 tests |
| `fix: keep the few-games label on its own line under the score` | Found by looking |

**Mutation check:** `<=` instead of `<` (so exactly 20 games counts as few)
failed exactly `callsFewerThanTwentyGamesFew`, the test of the boundary.

One honest slip: the first red commit didn't compile for the wrong reason (a
`"` inside a Java string, unescaped). Red must fail because the code is
missing, not because the test is broken, so it was fixed before moving on.

## Your turn

Change `FEW_GAMES` to 30, run the app, and open the openings page sorted by
score. How many rows are marked now? Then put it back, and run the tests: which
test tells you if you forgot?
