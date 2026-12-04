# Lesson 20: one place for each rule, a refactor

#63 changes no behaviour. Every page answers exactly as before; what changes
is how many places each rule lives in. The Sprint 3 retro found three rules
written several times over. This lesson removes the copies, one `refactor:`
commit each, with the existing tests as the safety net.

## What a refactor is, and how you know it's safe

A **refactor** changes the shape of the code without changing what it does.
The proof is the tests: all 295 passed before, and the same 295 pass after,
**without a single test being edited**. If a refactor needs a test changed,
it changed behaviour, and it isn't a refactor.

That's why there's no red commit this time. The tests already describe the
behaviour; the job is to keep them green while the code moves.

## Rule 1: what a row of results is

`ResultRow`, `OpeningRow` and `TreeMove` each carried the same two methods,
word for word:

```java
public double score() { return Score.of(wins, draws, games); }
public int[] percentages() { return Percentages.of(wins, draws, losses); }
```

They're three kinds of the same thing: a count of games won, drawn and lost.
In Java, "these are all a kind of X" is an **interface**:

```java
public interface Tally {
    int games();
    int wins();
    int draws();
    int losses();

    default double score() {
        return (wins() + draws() / 2.0) * 100 / games();
    }

    default int[] percentages() {
        return Percentages.of(wins(), draws(), losses());
    }
}
```

```java
public record OpeningRow(String opening, String color,
                         int games, int wins, int draws, int losses) implements Tally {
}
```

Two things make this short:

- **A record's components are methods.** `OpeningRow` already has `games()`,
  `wins()` and so on, so it satisfies the interface's four abstract methods
  without writing anything.
- **`default` methods** have a body inside the interface. Every class that
  implements `Tally` gets `score()` and `percentages()` for free.

`Score` (a class that only held that one formula) is gone: the formula now
lives where it belongs.

## Rule 2: "never imported" answers 404

Seven controllers started the same way:

```java
return players.findByUsername(username)
        .map(player -> new ModelAndView("results") ...)
        .orElseGet(() -> new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                .addObject("username", username));
```

Now they say:

```java
return new ModelAndView("results")
        .addObject("player", players.require(username))
        .addObject("rows", results.resultsOf(username));
```

Three small pieces make that work.

**1. `require`, a default method on the repository interface.**

```java
default ImportedPlayer require(String username) {
    return findByUsername(username).orElseThrow(() -> new PlayerNotImportedException(username));
}
```

`orElseThrow` gives the player, or throws if there isn't one. Because it's a
`default` method on the interface, the real repository *and* every test stub
have it, unchanged.

**2. An exception that says what went wrong.** `PlayerNotImportedException`
carries the username, so whoever handles it can say who wasn't found.

**3. One handler for every controller.**

```java
@ControllerAdvice
class PlayerNotImportedHandler {

    @ExceptionHandler(PlayerNotImportedException.class)
    ModelAndView notImported(PlayerNotImportedException e) {
        return new ModelAndView("player-not-found", HttpStatus.NOT_FOUND)
                .addObject("username", e.username());
    }
}
```

`@ControllerAdvice` is advice for *all* controllers. When any of them throws
this exception, Spring calls `notImported` instead of showing an error, and
its answer is sent as if the controller had returned it.

The controller now reads as its happy path: get the player, get the data,
show the page. "What if there's no player" is said once, for everyone.

Of the three options listed in the issue, this one is the least machinery.
The alternative, a resolver that hands controllers an `ImportedPlayer`
parameter, would hide the lookup completely, but it's harder to follow for
someone reading a controller for the first time.

### The mutation check

With `@ControllerAdvice` removed on purpose, exactly seven tests failed, one
per page: each page's `answersNotFoundForSomeoneNeverImported`. Nothing else
did. That's the evidence that every page goes through the one handler, and
that each page's test still guards it.

## Rule 3: the cells of a row of results

Three templates ended each row with the same five cells: games, won, drawn,
lost, score. Thymeleaf's answer is a **fragment**, a piece of template
written once and inserted by name:

```html
<!-- fragments/tally.html -->
<th:block th:fragment="cells(tally)" th:with="shares=${tally.percentages()}">
  <td class="num" th:text="${#numbers.formatInteger(tally.games(), 1, 'COMMA')}">10</td>
  <td class="num" th:text="|${shares[0]}%|">30%</td>
  <td class="num" th:text="|${shares[1]}%|">20%</td>
  <td class="num" th:text="|${shares[2]}%|">50%</td>
  <td class="num" th:text="|${#numbers.formatDecimal(tally.score(), 1, 1)}%|">40.0%</td>
</th:block>
```

```html
<!-- results.html, openings.html, tree.html -->
<td th:replace="~{fragments/tally :: cells(${row})}"></td>
```

- `th:fragment="cells(tally)"` names the fragment and its parameter.
- `th:replace` swaps the placeholder `<td>` for the fragment's contents.
- `th:block` leaves no tag of its own, so the five `<td>`s land straight in
  the row.

The fragment's parameter is "any `Tally`": rule 1 is what makes rule 3
possible. That's the point of #65, next: marking small samples becomes a
change in this one fragment instead of three templates.

A last detail: comments written `<!--/* ... */-->` are Thymeleaf's own. They
are removed before the page is sent, so notes meant for the developer don't
reach the browser. A plain `<!-- ... -->` would.

## Checked on real data

The same numbers as before on all three pages (Pirc Defense as Black: 566
games, 49.9%; after 1.e4, 1...e5: 915 games, 51.3%), every row with the same
cells, and a never-imported player still answered 404.

## How it was built

| Commit | Step |
|---|---|
| `refactor: give every row of results one shape, with the score worked out once` | `Tally`; 295 tests pass |
| `refactor: find the imported player behind a page in one place, with one 404` | `require`, the exception, the handler; 295 pass |
| `refactor: draw a row's games, shares and score from one fragment` | `fragments/tally.html`; 295 pass |

No test was changed.

## Your turn

`GamesController` and `OpeningTreeController` still share one more block:
read `?moves=`, walk the line, and answer `tree-not-found` if it fails. Try
the same move yourself, on a branch: a `PositionNotFoundException` and a
handler. What does the handler need from the exception to fill in the page
(look at what `tree-not-found.html` uses)? Run the tests: they should all
still pass without being changed.
